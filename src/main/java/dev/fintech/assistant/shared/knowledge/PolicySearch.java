package dev.fintech.assistant.shared.knowledge;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

@Component
public class PolicySearch {
    private static final Pattern CODE = Pattern.compile("(?i)\\bE[0-9]+\\b");
    private final EmbeddingModel embeddings;
    private SimpleVectorStore index;

    public PolicySearch(EmbeddingModel embeddings) {
        this.embeddings = embeddings;
    }

    // Publish only a complete index. A failed first load can be retried.
    public synchronized SimpleVectorStore index() {
        if (index != null) return index;
        var chunks = new ArrayList<Document>();
        try {
            var resources = new PathMatchingResourcePatternResolver().getResources("classpath*:knowledge/*.md");
            for (var resource : resources) {
                var paragraphs = resource.getContentAsString(StandardCharsets.UTF_8).strip().split("\\R\\s*\\R");
                for (int i = 2; i < paragraphs.length; i++) {
                    var text = paragraphs[0] + "\n" + paragraphs[1] + "\n" + paragraphs[i];
                    chunks.add(new Document(text, Map.of("source", resource.getFilename(), "paragraph", i - 1)));
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        if (chunks.isEmpty()) throw new IllegalStateException("Missing demo policies");
        var candidate = SimpleVectorStore.builder(embeddings).build();
        candidate.add(chunks);
        index = candidate;
        return index;
    }

    public record Passage(String source, String text) {}

    @Tool(description = """
            Search fictional bank policies. Use a short Spanish topic, or the exact error code from
            transaction evidence. Returns candidate passages. An unrelated passage is not evidence.
            For fees, limits, disputes, refunds and error meanings always consult this tool.
            """)
    public List<Passage> searchPolicies(String query) {
        return retrieve(query);
    }

    public List<Passage> retrieve(String query) {
        var codes = CODE.matcher(query).results().map(m -> m.group().toUpperCase(java.util.Locale.ROOT)).toList();
        var request = SearchRequest.builder().query(query).topK(codes.isEmpty() ? 3 : 10)
                .similarityThreshold(codes.isEmpty() ? 0.45 : 0).build();
        return index().similaritySearch(request).stream()
                .filter(doc -> codes.isEmpty() || CODE.matcher(doc.getText()).results()
                        .anyMatch(match -> codes.contains(match.group())))
                .map(doc -> new Passage(doc.getMetadata().get("source").toString(), doc.getText()))
                .toList();
    }
}
