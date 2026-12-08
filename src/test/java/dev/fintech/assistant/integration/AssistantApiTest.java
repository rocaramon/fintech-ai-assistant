package dev.fintech.assistant.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import dev.fintech.assistant.api.AssistantRequest;
import dev.fintech.assistant.shared.model.Answer;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
    @Autowired MeterRegistry meters;

    private static String toolCall(String name, String arguments) {
        return "{\"role\":\"assistant\",\"content\":\"\",\"tool_calls\":[{"
                + "\"function\":{\"name\":\"" + name + "\",\"arguments\":"
                + arguments + "}}]}";
    }

    @DynamicPropertySource
    static void configureProvider(DynamicPropertyRegistry properties) throws IOException {
        provider = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        provider.createContext("/api/chat", exchange -> {
            JsonNode request = JSON.readTree(exchange.getRequestBody());
            requests.add(request);
            var messages = request.path("messages");
            boolean hasResult = messages.findValuesAsText("role").contains("tool");
            String lastUserText = "";
            for (JsonNode message : messages) {
                if (message.path("role").asText().equals("user")) {
                    lastUserText = message.path("content").asText();
                }
            }
            boolean declinedPurchase = lastUserText.contains("última compra rechazada");
            boolean errorFollowUp = lastUserText.contains("significa ese código de error");
            String message;
            if (declinedPurchase && !hasResult) {
                message = toolCall("getTransactionById", "{\"id\":\"TX002\"}");
            } else if (errorFollowUp && messages.toString().contains("TX002") && !hasResult
                    && request.path("tools").findValuesAsText("name").contains("searchPolicies")) {
                message = toolCall("searchPolicies", "{\"query\":\"E001\"}");
            } else if (declinedPurchase || errorFollowUp || lastUserText.contains("E999")) {
                String output = lastUserText.contains("E999")
                        ? JSON.writeValueAsString(new Answer(
                                "Ese código no está documentado.", java.util.List.of(), true))
                        : lastUserText.contains("significa ese código")
                                ? JSON.writeValueAsString(new Answer(
                                        "E001 indica saldo disponible insuficiente.",
                                        messages.toString().contains("TX002") ? java.util.List.of("TX002") : java.util.List.of(),
                                        false))
                                : JSON.writeValueAsString(new Answer(
                                        "TX002 fue una compra rechazada con E001.",
                                        java.util.List.of("TX002"), false));
                message = JSON.writeValueAsString(java.util.Map.of("role", "assistant", "content", output));
            } else if (hasResult && (messages.toString().contains("getTransactionById")
                    || messages.toString().contains("searchPolicies"))) {
                message = JSON.writeValueAsString(java.util.Map.of("role", "assistant", "content",
                        "{\"answer\":\"HEB Centro, 225.00 MXN.\",\"transactionIds\":[\"TX001\"],\"requiresHumanReview\":false}"));
            } else {
                message = toolCall("getTransactionById", "{\"id\":\"TX001\"}");
            }
            var lastText = messages.get(messages.size() - 1).path("content").asText();
            if (lastText.startsWith("fixture:")) {
                String output = switch (lastText) {
                    case "fixture:blank" -> "";
                    case "fixture:invalid" -> "{invalid";
                    default -> JSON.writeValueAsString(new Answer("OK", java.util.List.of(), false));
                };
                message = JSON.writeValueAsString(java.util.Map.of("role", "assistant", "content", output));
            }
            byte[] bytes = ("{\"model\":\"fixture\",\"done\":true,\"message\":" + message + "}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var body = exchange.getResponseBody()) { body.write(bytes); }
        });
        provider.createContext("/api/embed", exchange -> {
            byte[] body = """
                    {"model":"fixture","embeddings":[[1.0,0.0]]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        provider.start();
        properties.add("spring.ai.ollama.base-url", () -> "http://127.0.0.1:" + provider.getAddress().getPort());
        properties.add("management.tracing.sampling.probability", () -> "0.0");
    }

    @org.junit.jupiter.api.BeforeEach
    void clearRequests() { requests.clear(); }

    @AfterAll
    static void stopProvider() { provider.stop(0); }

    @ParameterizedTest
    @ValueSource(strings = {"1", "2", "3", "3.1", "3.2", "5"})
    void preservesHttpContract(String version) throws Exception {
        turn(version, "DEMO-001", "contract", " ").andExpect(status().isBadRequest());
        turn(version, "unknown", "contract", "Show me TX001").andExpect(status().isNotFound());
        assertThat(requests).isEmpty();

        turn(version, "DEMO-001", "contract", "Show me TX001").andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").isString())
                .andExpect(jsonPath("$.transactionIds[0]").value("TX001"))
                .andExpect(jsonPath("$.requiresHumanReview").value(false));
        turn(version, "DEMO-002", "foreign-contract", "Show me TX001").andExpect(status().isBadGateway());
    }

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

    private org.springframework.test.web.servlet.ResultActions turn(String version, String account,
            String conversation, String question) throws Exception {
        var body = new AssistantRequest(conversation, account, question);
        return mvc.perform(post("/api/v" + version + "/assistant").contentType("application/json")
                .content(JSON.writeValueAsString(body)));
    }

    @Test
    void v3MemoryAdvisorScopesHistoryByAccountConversationAndVersion() throws Exception {
        turn("3", "DEMO-001", "isolation", "fixture:remember").andExpect(status().isOk());
        turn("3", "DEMO-001", "isolation", "fixture:blank").andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresHumanReview").value(true))
                .andExpect(jsonPath("$.transactionIds").isEmpty());
        turn("3", "DEMO-001", "isolation", "fixture:invalid").andExpect(status().isBadGateway());
        turn("3", "DEMO-001", "isolation", "fixture:followup").andExpect(status().isOk());
        assertThat(requests.getLast().path("messages").toString())
                .contains("fixture:remember", "fixture:blank", "fixture:invalid");
        turn("3", "DEMO-002", "isolation", "fixture:probe").andExpect(status().isOk());
        assertThat(requests.getLast().path("messages").toString()).doesNotContain("fixture:remember");
        turn("3", "DEMO-001", "another", "fixture:probe").andExpect(status().isOk());
        assertThat(requests.getLast().path("messages").toString()).doesNotContain("fixture:remember");
        turn("2", "DEMO-001", "isolation", "fixture:probe").andExpect(status().isOk());
        assertThat(requests.getLast().path("messages").toString()).doesNotContain("fixture:remember");
    }

    @ParameterizedTest
    @ValueSource(strings = {"3", "3.2"})
    void resolvesAnErrorFromVerifiedLedgerEvidenceAcrossTurns(String version) throws Exception {
        turn(version, "DEMO-001", "decline", "¿Cuál fue mi última compra rechazada?")
                .andExpect(status().isOk()).andExpect(jsonPath("$.transactionIds[0]").value("TX002"));
        turn(version, "DEMO-001", "decline", "¿Qué significa ese código de error?")
                .andExpect(status().isOk()).andExpect(jsonPath("$.transactionIds[0]").value("TX002"))
                .andExpect(jsonPath("$.answer", org.hamcrest.Matchers.containsString("saldo disponible insuficiente")));
        turn(version, "DEMO-002", "decline", "¿Qué significa ese código de error?")
                .andExpect(status().isOk()).andExpect(jsonPath("$.transactionIds").isEmpty());
        turn(version, "DEMO-001", "decline", "¿Qué significa E999?")
                .andExpect(status().isOk()).andExpect(jsonPath("$.requiresHumanReview").value(true));
    }

    @Test
    void v3CannotLookUpAnotherAccountsTransaction() throws Exception {
        turn("3", "DEMO-002", "foreign", "Show me TX001 from DEMO-001").andExpect(status().isBadGateway());
        var messages = requests.getLast().path("messages");
        assertThat(messages.get(messages.size() - 1).path("content").asText()).isEqualTo("[]");
    }

    @Test
    void v5RecordsValidationAndRequestMetricsWithoutAccountTags() throws Exception {
        var validationCounter = meters.counter("fintech.ai.structured.output", "result", "valid");
        double validationsBefore = validationCounter.count();

        turn("5", "DEMO-001", "observability", "Show me TX001")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionIds[0]").value("TX001"));

        assertThat(validationCounter.count()).isEqualTo(validationsBefore + 1);
        assertThat(requests.getFirst().path("tools").findValuesAsText("name"))
                .contains("getTransactionById", "searchTransactions", "getTransactionSummary", "searchPolicies");
        assertThat(meters.find("fintech.ai.assistant.request").timer().count()).isPositive();

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        "/actuator/metrics/fintech.ai.structured.output")
                        .param("tag", "result:valid"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("fintech.ai.structured.output"));
    }

    @Test
    void rejectsBlankQuestion() throws Exception {
        mvc.perform(post("/api/v1/assistant").contentType("application/json")
                .content("""
                        {"accountId":"DEMO-001","conversationId":"demo","question":" "}
                        """)).andExpect(status().isBadRequest());
    }
}
