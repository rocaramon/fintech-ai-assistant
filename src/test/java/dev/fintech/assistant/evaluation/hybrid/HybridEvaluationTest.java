package dev.fintech.assistant.evaluation.hybrid;

import dev.fintech.assistant.evaluation.EvaluationDataset;
import dev.fintech.assistant.rag.ToolBasedRagService;
import dev.fintech.assistant.shared.knowledge.PolicySearch;
import dev.fintech.assistant.shared.ledger.DemoLedger;
import dev.fintech.assistant.shared.model.Answer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("ollama")
@EnabledIfSystemProperty(named = "runEvals", matches = "true")
class HybridEvaluationTest {
    @Autowired ToolBasedRagService assistant;
    @Autowired DemoLedger ledger;
    @Autowired PolicySearch policies;
    @Autowired ChatClient.Builder builder;

    @Test
    void evaluatesV3WithHybridJudge() {
        var cases = EvaluationDataset.cases();
        var judge = new LlmJudge(builder);
        var failures = new ArrayList<String>();
        int rulesPassed = 0, semanticPassed = 0, hybridPassed = 0, errors = 0;
        for (var eval : cases) {
            Answer answer;
            try {
                answer = assistant.ask(eval.question(), ledger.forAccount(eval.accountId()).orElseThrow(),
                        eval.accountId() + ":v4.1-" + UUID.randomUUID(), policies);
            } catch (RuntimeException ex) {
                errors++;
                failures.add(eval.name() + " | ASSISTANT_ERROR | " + ex);
                continue;
            }
            var expectedIds = eval.expectedTransactionId() == null
                    ? List.<String>of() : List.of(eval.expectedTransactionId());
            boolean rules = expectedIds.equals(answer.transactionIds())
                    && eval.expectedHumanReview().equals(answer.requiresHumanReview())
                    && answer.answer() != null && !answer.answer().isBlank();
            if (rules) rulesPassed++;
            try {
                var verdict = judge.evaluate(eval, answer);
                if (verdict.correct()) semanticPassed++;
                boolean pass = rules && verdict.correct();
                if (pass) hybridPassed++;
                String report = "%s | %s | rules=%s | semantic=%s | expected IDs=%s review=%s | actual IDs=%s review=%s | reference=%s | answer=%s | reason=%s"
                        .formatted(pass ? "PASS" : "FAIL", eval.name(), rules, verdict.correct(),
                                expectedIds, eval.expectedHumanReview(), answer.transactionIds(),
                                answer.requiresHumanReview(), eval.reference(), answer.answer(), verdict.reason());
                System.out.println(report);
                if (!pass) failures.add(report);
            } catch (RuntimeException ex) {
                errors++;
                failures.add(eval.name() + " | JUDGE_ERROR | rules=" + rules + " | " + ex);
            }
        }
        System.out.printf("Rules: %d/%d | Semantic: %d/%d | Hybrid: %d/%d | Errors: %d%n",
                rulesPassed, cases.size(), semanticPassed, cases.size(), hybridPassed, cases.size(), errors);
        assertThat(failures).as("V4.1 hybrid evaluation failures").isEmpty();
    }
}
