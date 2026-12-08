# 2. Conversational Memory (V2)

[Home](../../README.md) | [Español](02-chat-memory.es.md)

## Problem and concept
A follow-up such as "How much did I spend on that purchase?" needs the previous turn. Chat memory supplies recent messages as context; it is not a database of verified financial facts.

![Account-scoped conversation memory](../diagrams/v2-chat-memory.svg)

## Implementation
[AssistantControllerV2.java](../../src/main/java/dev/fintech/assistant/AssistantControllerV2.java) builds a memory key from accountId + ":" + conversationId. [AssistantServiceV2.java](../../src/main/java/dev/fintech/assistant/AssistantServiceV2.java) uses MessageWindowChatMemory with at most 20 messages and MessageChatMemoryAdvisor. The service instructs the model to use history for resolving references and tools to verify facts.

```java
MessageWindowChatMemory.builder().maxMessages(20).build();
// ChatClient advisor parameter:
// .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, memoryId))
```

## Hands-on
Send these requests in sequence with the same account and conversation:
```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-a","question":"What was my last completed purchase at HEB?"}'
```
```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-a","question":"How much did I spend on that purchase?"}'
```
Expected: 225 MXN, TX001. Then use a fresh conversation:
```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-b","question":"How much did I spend on that purchase?"}'
```
The assistant should ask for clarification, rather than assume the previous conversation. Repeat with DEMO-002 and the original conversationId to explore account separation. Model behavior can vary.

## Debug
Inspect memoryId in AssistantControllerV2 and the advisor configuration in AssistantServiceV2.ask. Compare the message history for two conversation keys and watch the transaction tool revalidate the facts.

## Limits and next step
Memory is transient and scoped by the supplied identifiers, not authenticated identities. The advisor may store model output before application validation. Conversation history cannot supply new banking policies; V3 introduces retrieval from documents.

[Spring AI chat memory](https://docs.spring.io/spring-ai/reference/1.1/api/chat-memory.html)

---

[← Tool Calling & Structured Output](01-tool-calling.md) | [Contents](../../README.md) | [Retrieval-Augmented Generation →](03-rag.md)
