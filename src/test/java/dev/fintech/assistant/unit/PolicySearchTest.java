package dev.fintech.assistant.unit;

import dev.fintech.assistant.shared.knowledge.PolicySearch;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class PolicySearchTest {
    @Test
    void retriesFailedIndexAndEmbedsEachPolicyChunkOnlyOnceAfterSuccess() {
        var embeddings = mock(EmbeddingModel.class);
        var vector = new float[] {1, 0};
        when(embeddings.embed(any(Document.class))).thenThrow(new IllegalStateException("offline"))
                .thenReturn(vector);
        when(embeddings.embed(anyString())).thenReturn(vector);
        var policies = new PolicySearch(embeddings);

        assertThatThrownBy(() -> policies.searchPolicies("E001")).hasMessage("offline");
        assertThat(policies.searchPolicies("E001")).singleElement().satisfies(p -> {
            assertThat(p.source()).isEqualTo("error-codes.md");
            assertThat(p.text()).contains("saldo disponible insuficiente").doesNotContain("E002", "E005");
        });
        clearInvocations(embeddings);
        assertThat(policies.searchPolicies("E999")).isEmpty();
        verify(embeddings, never()).embed(any(Document.class));
    }
}
