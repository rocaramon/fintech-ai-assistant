# Unit 02 · Conversational Memory

*Preserve conversational context*

[Home](../../README.md) | [Español](02-chat-memory.es.md)

## Customer use case
**Customer:** “How much were my latest purchases at HEB and Costco?”

**Expected answer:** “HEB: $225.00 MXN. Costco: $2,100.50 MXN.”

**Customer:** “And the previous one at Costco?”

**Expected answer:** “Your previous purchase was $2,122.43 MXN.”

Conversation history supplies the reference to the earlier purchase. To isolate the effect of memory, also start a conversation about Costco alone and follow it with “And the previous one?”. Without that context, the second question does not identify a merchant.

## Problem and concept
A follow-up such as "How much did I spend on that purchase?" needs the previous turn. Chat memory supplies recent messages as context; it is not a database of verified financial facts.

![Account-scoped conversation memory](../diagrams/v2-chat-memory.svg)

## Implementation
[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) builds a memory key from accountId + ":" + conversationId. [MemoryService.java](../../src/main/java/dev/fintech/assistant/memory/MemoryService.java) uses MessageWindowChatMemory with at most 20 messages and MessageChatMemoryAdvisor. The service instructs the model to use history for resolving references and tools to verify facts.

```java
MessageWindowChatMemory.builder().maxMessages(20).build();
// ChatClient advisor parameter:
// .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, memoryId))
```

## Hands-on
Reproduce the first two turns of the illustration on the memory endpoint. Do not reuse a V1 conversation: implementations have independent memories.

```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-demo","question":"How much were my latest purchases at HEB and Costco?"}'
```

```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-demo","question":"And the previous one at Costco?"}'
```

Expected: TX050, $2,122.43 MXN in the second answer. Inspect conversation history and transaction lookup; the result should come from the ledger, not memory alone.

### Isolate the effect of memory

```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-a","question":"How much was my latest purchase at Costco?"}'
```

```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-a","question":"And the previous one?"}'
```

Expected: TX005 ($2,100.50 MXN), then TX050 ($2,122.43 MXN). Repeat only the second question with a fresh conversation ID:

```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-b","question":"And the previous one?"}'
```

The assistant should ask for clarification because the merchant is absent from the history. Repeat with DEMO-002 and the original conversationId to explore account separation. Also compare with V1, which is stateless across requests. Model behavior can vary.

## Debug
Inspect AssistantController.memoryId and the advisor configuration in MemoryService.ask. Compare the message history for two conversation keys and watch the transaction tool revalidate the facts.

## Limits and next step
Memory is transient and scoped by the supplied identifiers, not authenticated identities. The advisor may store model output before application validation. Conversation history cannot supply new banking policies; the RAG chapter introduces retrieval from documents.

[Spring AI chat memory](https://docs.spring.io/spring-ai/reference/1.1/api/chat-memory.html)

---

[← Tool Calling & Structured Output](01-tool-calling.md) | [Contents](../../README.md) | [Retrieval-Augmented Generation →](03-rag.md)
