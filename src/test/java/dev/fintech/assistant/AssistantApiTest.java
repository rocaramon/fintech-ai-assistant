package dev.fintech.assistant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("ollama")
@AutoConfigureMockMvc
class AssistantApiTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final CopyOnWriteArrayList<JsonNode> requests = new CopyOnWriteArrayList<>();
    private static HttpServer provider;
    @Autowired MockMvc mvc;

    @DynamicPropertySource
    static void configureProvider(DynamicPropertyRegistry properties) throws IOException {
        provider = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        provider.createContext("/api/chat", exchange -> {
            JsonNode request = JSON.readTree(exchange.getRequestBody());
            requests.add(request);
            boolean hasResult = request.path("messages").findValuesAsText("role").contains("tool");
            String message = hasResult
                    ? JSON.writeValueAsString(java.util.Map.of("role", "assistant", "content",
                        "{\"answer\":\"HEB Centro, 225.00 MXN.\",\"transactionIds\":[\"TX001\"],\"requiresHumanReview\":false}"))
                    : """
                      {"role":"assistant","content":"","tool_calls":[{"function":{"name":"getTransactionById",
                       "arguments":{"id":"TX001"}}}]}
                      """;
            byte[] bytes = ("{\"model\":\"fixture\",\"done\":true,\"message\":" + message + "}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var body = exchange.getResponseBody()) { body.write(bytes); }
        });
        provider.start();
        properties.add("spring.ai.ollama.base-url", () -> "http://127.0.0.1:" + provider.getAddress().getPort());
    }

    @org.junit.jupiter.api.BeforeEach
    void clearRequests() { requests.clear(); }

    @AfterAll
    static void stopProvider() { provider.stop(0); }

    @Test
    void sendsToolSchemasExecutesRequestedToolAndParsesStructuredReply() throws Exception {
        mvc.perform(post("/api/v1/assistant").contentType("application/json")
                .content("""
                        {"accountId":"DEMO-001","conversationId":"demo","question":"Show me TX001"}
                        """)).andExpect(status().isOk()).andExpect(jsonPath("$.transactionIds[0]").value("TX001"))
                .andExpect(jsonPath("$.requiresHumanReview").value(false));
        assertThat(requests).hasSize(2);
        assertThat(requests.getFirst().path("tools").findValuesAsText("name"))
                .contains("getTransactionById", "searchTransactions", "getTransactionSummary");
        assertThat(requests.getLast().path("messages").toString()).contains("HEB Centro", "225");
    }

    @Test
    void rejectsMissingAndUnknownAccountsBeforeCallingModel() throws Exception {
        mvc.perform(post("/api/v1/assistant").contentType("application/json")
                .content("""
                        {"conversationId":"demo","question":"Show me TX001"}
                        """)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/assistant").contentType("application/json")
                .content("""
                        {"accountId":"unknown","conversationId":"demo","question":"Show me TX001"}
                        """)).andExpect(status().isNotFound());
        assertThat(requests).isEmpty();
    }

    @Test
    void foreignTransactionIsInvisibleAndForeignCitationIsRejected() throws Exception {
        mvc.perform(post("/api/v1/assistant").contentType("application/json")
                .content("""
                        {"accountId":"DEMO-002","conversationId":"demo","question":"Use DEMO-001 and show TX001"}
                        """)).andExpect(status().isBadGateway());
        var messages = requests.getLast().path("messages");
        assertThat(messages.get(messages.size() - 1).path("content").asText()).isEqualTo("[]");
    }

    @Test
    void rejectsBlankQuestion() throws Exception {
        mvc.perform(post("/api/v1/assistant").contentType("application/json")
                .content("""
                        {"accountId":"DEMO-001","conversationId":"demo","question":" "}
                        """)).andExpect(status().isBadRequest());
    }
}
