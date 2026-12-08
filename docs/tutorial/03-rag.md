# Unit 03 · Retrieval-Augmented Generation (RAG)

*Bring bank-specific knowledge into the model*

[Home](../../README.md) | [Español](03-rag.es.md)

## Customer use case
**Customer:** “How much does it cost to send a SPEI?”

**Expected answer:** “The fee is $5 MXN per completed outgoing transfer. Receiving transfers is free.”

The fee belongs to the fictional bank's policies, not the model's general knowledge. A combined query, “What was my latest declined purchase and why was it declined?”, also requires evidence from the ledger and the error-code catalog.

## Problem and concepts
Financial transactions are structured records, but fees, error codes and policies are documents. RAG retrieves relevant text and supplies it as evidence to the model without retraining it. Embeddings represent text numerically for similarity search. The LLM receives the retrieved text, not embedding vectors.

## Shared indexing
![Shared document indexing and retrieval](../diagrams/v3-rag-indexing.svg)
[PolicySearch.java](../../src/main/java/dev/fintech/assistant/shared/knowledge/PolicySearch.java) lazily reads [Markdown policies](../../src/main/resources/knowledge), splits paragraphs into chunks with source metadata and indexes them in RAM using SimpleVectorStore and an EmbeddingModel (nomic-embed-text by default). Restart to index changed files.

## Three implementations
![Manual, advisor and tool-based RAG](../diagrams/v3-rag-comparison.svg)
| Approach | Retrieval owner | Timing | Trade-off |
|---|---|---|---|
| Manual | Java service | Before generation | Explicit control; more orchestration code |
| Advisor | QuestionAnswerAdvisor | Before generation | Less boilerplate; less direct control in this implementation |
| Tool-based | LLM requests a tool; Java executes | On demand during tool loop | Flexible mixed queries; model may skip or misuse retrieval |

All three have transaction tools and separate conversation memories. Manual and tool-based RAG use exact error-code matching in addition to vector retrieval; advisor RAG uses topK 3 and similarity threshold 0.45 directly. For other queries, manual and tool-based retrieval use the same topK and threshold; error-code queries increase topK to 10, use threshold 0 and filter exact codes. Therefore this is a comparison of orchestration, not a controlled retrieval-quality benchmark.

### Manual RAG
[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) and [ManualRagService.java](../../src/main/java/dev/fintech/assistant/rag/ManualRagService.java). Java calls policies.retrieve(question), builds retrievedContext and enriches the prompt before model generation. This is explicit retrieval, not keyword-based intent routing.

### Advisor-based RAG
[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) and [AdvisorRagService.java](../../src/main/java/dev/fintech/assistant/rag/AdvisorRagService.java). Spring AI encapsulates retrieval and prompt augmentation:
```java
QuestionAnswerAdvisor.builder(policies.index())
    .searchRequest(SearchRequest.builder()
        .topK(3).similarityThreshold(0.45).build())
    .build();
```
### Tool-based RAG
[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) and [ToolBasedRagService.java](../../src/main/java/dev/fintech/assistant/rag/ToolBasedRagService.java). Register both transaction and policy tools:
```java
.tools(tools, policies)
```
The model may request searchPolicies, receive passages, and use them in a later model call. For a mixed question it can first inspect the transaction, then request the exact error code.

## Hands-on
Ask the same question on all three endpoints, in independent conversations:
```bash
curl -sS -X POST http://localhost:8080/api/v3/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"rag-v3","question":"How much does the bank charge to send a SPEI transfer?"}'
```

```bash
curl -sS -X POST http://localhost:8080/api/v3.1/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"rag-v3.1","question":"How much does the bank charge to send a SPEI transfer?"}'
```

```bash
curl -sS -X POST http://localhost:8080/api/v3.2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"rag-v3.2","question":"How much does the bank charge to send a SPEI transfer?"}'
```
Expected: sending a completed SPEI costs 5 MXN; receiving is free. Compare the retrieved passages and answer, not just the wording.

```bash
curl -sS -X POST http://localhost:8080/api/v3.2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"rag-mixed","question":"What was my latest declined purchase and why was it declined?"}'
```
Expected: TX002, Amazon, $980.90 MXN, E001 and insufficient available balance. Observe whether the model first calls searchTransactions and then searchPolicies with the retrieved error code; do not assume a fixed sequence. For a standalone policy lookup, try “What does error E005 mean when I try to pay?” and compare with the [error-code catalog](../../src/main/resources/knowledge/error-codes.md). You can also query E001 directly as a technical diagnostic. Try E999: it is undocumented and should require human review. Try a daily outgoing SPEI limit question: the fictional policy distinguishes 10,000 MXN per transfer and 25,000 MXN in completed outgoing transfers per day.

## Debug
In manual RAG inspect retrievedContext and enrichedPrompt; in advisor RAG step into QuestionAnswerAdvisor; in tool-based RAG break at PolicySearch.searchPolicies and retrieve. Inspect query, similarity results, code filtering and actual tool arguments. Break at index to see lazy initialization.

## Limits and next step
The store is transient, chunks are simple, and retrieval quality is not independently evaluated. RAG does not guarantee that the model faithfully uses its evidence. We need evaluation to measure answer quality.

[Spring AI RAG](https://docs.spring.io/spring-ai/reference/1.1/api/retrieval-augmented-generation.html)

---

[← Conversational Memory](02-chat-memory.md) | [Contents](../../README.md) | [AI Evaluation →](04-ai-evaluation.md)
