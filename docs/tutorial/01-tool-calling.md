# Unit 01 · Tool Calling & Structured Output

*Connect the model to customer data*

[Home](../../README.md) | [Español](01-tool-calling.es.md)

## Customer use case
**Customer:** “How much was my latest purchase at Costco?”

**Expected answer:** “Your latest Costco purchase was $2,100.50 MXN.”

The customer does not know the internal identifier TX005. The model must translate the request into a transaction lookup for account DEMO-001. If the customer asks about HEB and Costco together, the model can request multiple lookups and combine their results. Example amounts come from the synthetic ledger; they are not guaranteed model outputs.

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

### Combined question: Multiple Tool Calling

```bash
curl -sS -X POST http://localhost:8080/api/v1/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"tutorial-01-multi","question":"How much were my latest purchases at HEB and Costco?"}'
```

Expected: TX001 (HEB, $225.00 MXN) and TX005 (Costco, $2,100.50 MXN). Inspect whether the model requests two searchTransactions calls with merchant HEB and Costco, type PURCHASE, status COMPLETED, sort NEWEST and limit 1. The model may choose another valid sequence; the call count is not guaranteed. Check both amounts and IDs. Also try “How much did I spend this month?” and inspect the date filters and settledExpenses in getTransactionSummary.

### Natural-language lookup and account isolation
Try “What happened to my Amazon purchase for 980.90 pesos?”; record TX002 is declined. The customer does not need to know its ID. As an additional technical exercise, direct ID lookup remains useful for checking account isolation.

Try "Show me TX002" (Amazon, 980.90 MXN, declined, E001), then try the same ID from DEMO-002. The latter account must not expose TX002. The ledger snapshot uses Monterrey dates and covers the current and previous two calendar months.

## Debug
Put breakpoints in ToolCallingService.ask and TransactionTools.searchTransactions. Inspect filter, sort, limit, the returned rows and raw model output. To see the framework bridge, step into Spring AI's tool calling manager and method callback.

## Limits and next step
The assistant is stateless across HTTP requests. Account selection is not authentication; valid IDs do not prove the narrative is accurate. In the next chapter we add conversation memory without replacing the business logic.

[Spring AI tool calling](https://docs.spring.io/spring-ai/reference/1.1/api/tools.html)

---

[Contents](../../README.md) | [Conversational Memory →](02-chat-memory.md)
