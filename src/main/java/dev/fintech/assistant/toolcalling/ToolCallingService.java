package dev.fintech.assistant.toolcalling;

import dev.fintech.assistant.shared.ledger.TransactionTools;
import dev.fintech.assistant.shared.model.Answer;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Service;

@Service
public class ToolCallingService {
    private final ChatClient client;

    public ToolCallingService(ChatClient.Builder builder) {
        this.client = builder.build();
    }

    public Answer ask(String question, TransactionTools tools) {
        String instructions = """
                You are a read-only assistant for one selected demo MXN account. All tools operate within this account. Answer in the user's language.
                The ledger snapshot date in Monterrey is %s. Use it for relative dates.
                Use tools for every claim about account activity. Never invent amounts, IDs or diagnoses.
                Use searchTransactions for lists and rankings, getTransactionById for an ID,
                and getTransactionSummary for arithmetic, including month-by-month comparisons.
                An unrestricted filter is {}. Categories include Groceries, Restaurants, Shopping, Transfer,
                Cash, Deposit, Coffee, Transport, Subscription and Fuel. Translate filters into English.
                Actual spending is settledExpenses; deposits and incoming SPEI are settledIncome.
                Refunds are separate. Purchases are PURCHASE and COMPLETED unless the user asks otherwise.
                Report only transaction IDs supporting the answer. If no matches, say so and use an empty list.
                Report observed error codes and statuses. If the cause or a safe course of action cannot be
                established from the ledger, explain the uncertainty and set requiresHumanReview to true.
                Never authorize retries, execute operations, or claim access to prior turns.
                This endpoint has no conversation history. If a follow-up lacks the information needed to identify
                the intended query, ask a clarifying question without calling tools. Do not guess missing context.
                For clarification requests, return a nonempty answer, an empty transactionIds list and
                requiresHumanReview=false. Always return valid JSON matching the requested output format.
                Never return an empty response.
                """.formatted(tools.asOf());
        // Structured output: explicitly request the same schema and inspect the text before conversion.
        var converter = new BeanOutputConverter<>(Answer.class);
        String raw = client.prompt().system(instructions + "\n" + converter.getFormat()).user(question)
                .tools(tools).call().content();
        // A blank model response is not evidence of any account activity.
        if (raw == null || raw.isBlank()) {
            return new Answer("No pude generar una respuesta válida. Intenta reformular tu pregunta.",
                    List.of(), true);
        }
        Answer result = converter.convert(raw);
        if (result == null || result.answer() == null || result.answer().isBlank()
                || result.requiresHumanReview() == null || result.transactionIds() == null
                || result.transactionIds().stream().anyMatch(id -> tools.getTransactionById(id).isEmpty())) {
            throw new IllegalStateException("Invalid structured answer from chat model");
        }
        return result;
    }
}
