# 1. Tool Calling & Structured Output

[Home](../../README.md) | [Español](01-tool-calling.es.md)

## Problem
An LLM cannot know a customer's live transactions. We need a read-only interface to trusted business data rather than letting it invent amounts or IDs.

## Concept
Tool calling allows a model to request a named operation with JSON arguments. Spring AI executes the corresponding Java method and returns the result to the model. The model does not directly execute Java or access the ledger. Structured output constrains the response shape; Java checks it after conversion.

![Tool calling and structured response](../diagrams/v1-tool-calling.svg)

## Implementation
- [AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java): POST /api/v1/assistant, validates request and resolves the account.
- [ToolCallingService.java](../../src/main/java/dev/fintech/assistant/toolcalling/ToolCallingService.java): builds the prompt, registers tools, converts and validates the answer.
- [TransactionTools.java](../../src/main/java/dev/fintech/assistant/shared/ledger/TransactionTools.java): searchTransactions, getTransactionById, getTransactionSummary.
- [DemoLedger.java](../../src/main/java/dev/fintech/assistant/shared/ledger/DemoLedger.java) and [Transaction.java](../../src/main/java/dev/fintech/assistant/shared/ledger/Transaction.java): synthetic account data and domain model.

The central ChatClient pattern (simplified, not a standalone replacement):
```java
String raw = client.prompt()
    .system(instructions)
    .user(question)
    .tools(tools)
    .call()
    .content();
```

The actual service includes the BeanOutputConverter format in its prompt, converts the JSON to Answer and checks mandatory fields and account ownership of cited IDs. TransactionTools uses BigDecimal for arithmetic. For completed spending, use settledExpenses rather than summing declined or pending purchases.

## Hands-on
```bash
curl -sS -X POST http://localhost:8080/api/v1/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"tutorial-01","question":"What was my last completed purchase at HEB?"}'
```
Expected example:
```json
{
  "answer": "Your last completed purchase at HEB was 225 MXN.",
  "transactionIds": [
    "TX001"
  ],
  "requiresHumanReview": false
}
```

Try "Show me TX002" (Amazon, 980.90 MXN, declined, E001), then try the same ID from DEMO-002. The latter account must not expose TX002. The ledger snapshot uses Monterrey dates and covers the current and previous two calendar months.

## Debug
Put breakpoints in ToolCallingService.ask and TransactionTools.searchTransactions. Inspect filter, sort, limit, the returned rows and raw model output. To see the framework bridge, step into Spring AI's tool calling manager and method callback.

## Limits and next step
The assistant is stateless across HTTP requests. Account selection is not authentication; valid IDs do not prove the narrative is accurate. In the next chapter we add conversation memory without replacing the business logic.

[Spring AI tool calling](https://docs.spring.io/spring-ai/reference/1.1/api/tools.html)

---

[Contents](../../README.md) | [Conversational Memory →](02-chat-memory.md)
