package dev.fintech.assistant.observability;

import dev.fintech.assistant.shared.knowledge.PolicySearch;
import dev.fintech.assistant.shared.ledger.TransactionTools;
import dev.fintech.assistant.shared.model.Answer;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Service;

@Service
public class ObservabilityService {
    private final ChatClient client;
    private final ObservationRegistry observations;
    private final MeterRegistry meters;
    private final BeanOutputConverter<Answer> converter =
            new BeanOutputConverter<>(Answer.class);

    ObservabilityService(ChatClient.Builder builder, ObservationRegistry observations, MeterRegistry meters) {
        ChatMemory memory = MessageWindowChatMemory.builder()
                .maxMessages(20)
                .build();

        // OBSERVABILITY 3: Give the instrumented client its own conversation history.
        this.client = builder.clone()
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(memory).build())
                .build();
        this.observations = observations;
        this.meters = meters;
    }

    public Answer ask(String question, TransactionTools tools, String memoryId,
                      PolicySearch policies) {
        // OBSERVABILITY 4: Time the complete assistant operation and mark failures on its span.
        Observation request = Observation.createNotStarted("fintech.ai.assistant.request", observations)
                .lowCardinalityKeyValue("assistant.version", "v5");
        try (Observation.Scope scope = request.start().openScope()) {
            Answer result = answer(question, tools, memoryId, policies);
            request.lowCardinalityKeyValue("outcome", result.requiresHumanReview() ? "review" : "success");
            return result;
        } catch (RuntimeException ex) {
            request.error(ex);
            request.lowCardinalityKeyValue("outcome", "error");
            throw ex;
        } finally {
            request.stop();
        }
    }

    private Answer answer(String question, TransactionTools tools, String memoryId,
                                           PolicySearch policies) {
        String instructions = """
                You are a read-only assistant for one selected fictional MXN account. Answer in the user's language.
                The ledger snapshot date in Monterrey is %s. Use it for relative dates.
                Use ledger tools to verify every claim about account activity. Never invent amounts or IDs.
                Use searchTransactions for transaction lists and rankings, getTransactionById for an ID,
                and getTransactionSummary for arithmetic. For spending, use settledExpenses.
                Purchases are type PURCHASE. Their status is COMPLETED unless the user asks about rejected
                purchases. Transfers are merchant SPEI. SPEI_SENT is outgoing and SPEI_RECEIVED is incoming.
                For the newest transaction, use sort NEWEST and limit 1. Do not guess sort order.
                For a daily outgoing transfer limit, get the relevant day's completed SPEI_SENT rows and
                compare both the individual transfer and that day's total with their respective limits.
                For bank policy questions, call searchPolicies and base policy claims on its returned passages.
                For mixed questions, first use ledger tools if the relevant movement is not yet known.
                Then call searchPolicies with the observed status or exact error code when relevant.
                You may make another tool call after seeing a ledger result.
                Never use a policy document as evidence about a customer's transactions.
                Never use a transaction as evidence for a general bank policy.
                Cite only transaction IDs returned by the tools for this account.
                If no transaction matches, say so and return an empty transactionIds list.
                If the documents do not contain the requested policy or error code, say that the information
                is not documented and set requiresHumanReview to true.
                Use prior messages only to resolve references. Verify financial facts again using tools.
                If a reference is ambiguous, ask a clarification question without guessing.
                Never authorize retries or execute operations.
                Always return valid JSON matching the requested output format with a nonempty answer.
                Never return an empty response.
                """.formatted(tools.asOf());

        // OBSERVABILITY 5: Spring AI instruments the ChatClient, model, memory advisor, and tool calls.
        String raw = client.prompt()
                .system(instructions + "\n" + converter.getFormat())
                .user(question)
                .tools(tools, policies)
                .advisors(advisors -> advisors.param(ChatMemory.CONVERSATION_ID, memoryId))
                .call()
                .content();

        if (raw == null || raw.isBlank()) {
            countValidation("blank");
            return new Answer("No pude generar una respuesta válida. Intenta reformular tu pregunta.",
                    List.of(), true);
        }

        Answer result;
        try {
            result = converter.convert(raw);
        } catch (RuntimeException ex) {
            countValidation("conversion_error");
            throw ex;
        }
        if (result == null || result.answer() == null || result.answer().isBlank()
                || result.requiresHumanReview() == null || result.transactionIds() == null) {
            countValidation("validation_error");
            throw new IllegalStateException("Invalid structured answer from chat model");
        }
        if (result.transactionIds().stream().anyMatch(id -> tools.getTransactionById(id).isEmpty())) {
            countValidation("invalid_transaction_id");
            throw new IllegalStateException("Answer contains a transaction ID outside the selected account");
        }
        countValidation("valid");
        return result;
    }

    // OBSERVABILITY 6: Finite result tags add validation counts without account or conversation IDs.
    private void countValidation(String result) {
        meters.counter("fintech.ai.structured.output", "result", result).increment();
    }
}
