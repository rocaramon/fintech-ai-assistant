package dev.fintech.assistant;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("ollama")
@EnabledIfSystemProperty(named = "runEvals", matches = "true")
class AssistantV3EvaluationTest {
    private record Case(String name, String accountId, String question,
                        String expectedTransactionId, String expectedAnswerTerm,
                        Boolean expectedHumanReview) {}

    @Autowired AssistantServiceV3 assistant;
    @Autowired DemoLedger ledger;
    @Autowired PolicySearchV3 policies;

    @Test
    void evaluatesV3AgainstTheLocalModel() {
        List<Case> cases = List.of(
                new Case("RAG: SPEI fee", "DEMO-001",
                        "¿Cuánto cobra el banco por una transferencia SPEI?", null, "5 MXN", false),
                new Case("RAG: known error code", "DEMO-001",
                        "¿Qué significa el código E001?", null, "saldo disponible insuficiente", false),
                new Case("RAG: unknown error code", "DEMO-001",
                        "¿Qué significa el código E999?", null, "document", true),
                new Case("Ledger: exact transaction", "DEMO-001",
                        "Muéstrame TX002", "TX002", null, false),
                new Case("Ledger: latest declined purchase", "DEMO-001",
                        "¿Cuál fue mi última compra rechazada?", "TX002", null, false),
                new Case("Mixed: transaction and error policy", "DEMO-001",
                        "¿Qué significa el código E001 de TX002?", "TX002",
                        "saldo disponible insuficiente", false));

        var results = new ArrayList<String>();
        int passed = 0;
        for (int i = 0; i < cases.size(); i++) {
            Case eval = cases.get(i);
            String conversationId = "v4-eval-" + i;
            String result;
            boolean success = false;
            try {
                var answer = assistant.ask(eval.question(),
                        ledger.forAccount(eval.accountId()).orElseThrow(),
                        conversationId, policies);
                success = matches(eval, answer);
                result = "%s | expected id=%s term=%s review=%s | actual ids=%s review=%s | %s"
                        .formatted(eval.name(), eval.expectedTransactionId(), eval.expectedAnswerTerm(),
                                eval.expectedHumanReview(), answer.transactionIds(), answer.requiresHumanReview(),
                                answer.answer());
            } catch (RuntimeException ex) {
                result = "%s | ERROR | %s".formatted(eval.name(), ex.getMessage());
            }
            if (success) passed++;
            results.add((success ? "PASS | " : "FAIL | ") + result);
        }

        System.out.println("\nV3 local model evaluation");
        results.forEach(System.out::println);
        System.out.printf("Result: %d/%d cases passed%n%n", passed, cases.size());
        assertThat(passed).as("V3 local model evaluation cases passed").isEqualTo(cases.size());
    }

    private boolean matches(Case eval, AssistantService.Answer answer) {
        if (eval.expectedTransactionId() != null
                && !answer.transactionIds().contains(eval.expectedTransactionId())) return false;
        if (eval.expectedAnswerTerm() != null
                && !normalize(answer.answer()).contains(normalize(eval.expectedAnswerTerm()))) return false;
        return eval.expectedHumanReview() == null
                || eval.expectedHumanReview().equals(answer.requiresHumanReview());
    }

    private String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
