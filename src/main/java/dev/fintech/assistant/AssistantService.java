package dev.fintech.assistant;

import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class AssistantService {
    public record Answer(String answer, List<String> transactionIds, Boolean requiresHumanReview) {}

    private final ChatClient client;

    public AssistantService(ChatClient.Builder builder) {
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
                """.formatted(tools.asOf);
        Answer result = client.prompt().system(instructions).user(question)
                .tools(tools).call().entity(Answer.class);
        if (result == null || result.answer() == null || result.answer().isBlank()
                || result.requiresHumanReview() == null || result.transactionIds() == null
                || result.transactionIds().stream().anyMatch(id -> tools.getTransactionById(id).isEmpty())) {
            throw new IllegalStateException("Invalid structured answer from chat model");
        }
        return result;
    }
}
