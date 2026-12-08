package dev.fintech.assistant.memory;

import dev.fintech.assistant.shared.ledger.TransactionTools;
import dev.fintech.assistant.shared.model.Answer;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Service;

@Service
public class MemoryService {

    private final ChatClient client;

    public MemoryService(ChatClient.Builder builder) {
        // MEMORY 1: Keep up to 20 messages per conversation in RAM.
        ChatMemory memory = MessageWindowChatMemory.builder()
                .maxMessages(20)
                .build();

        // MEMORY 2: The advisor loads prior messages and saves new ones.
        // Clone the builder to keep the tool-calling endpoint stateless.
        this.client = builder.clone()
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(memory).build())
                .build();
    }

    public Answer ask(String question, TransactionTools tools, String memoryId) {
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
                Use prior conversation messages to resolve follow-up questions, but always use tools to verify current account facts.
                If the question lacks context even after considering the conversation history, ask a clarifying
                question without calling tools. Do not guess missing context.
                Never authorize retries or execute operations.
                For clarification requests, return a nonempty answer, an empty transactionIds list and
                requiresHumanReview=false. Always return valid JSON matching the requested output format.
                Never return an empty response.
                """.formatted(tools.asOf());
        // Structured output: explicitly request the same schema and inspect the text before conversion.
        var converter = new BeanOutputConverter<>(Answer.class);
        String raw = client.prompt().system(instructions + "\n" + converter.getFormat()).user(question)
                .tools(tools)
                // MEMORY 3: Choose the history belonging to this account and conversation.
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, memoryId))
                .call().content();
        // A blank model response is not evidence of any account activity.
        if (raw == null || raw.isBlank()) {
            return new Answer("No pude generar una respuesta válida. Intenta reformular tu pregunta.",
                    java.util.List.of(), true);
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
