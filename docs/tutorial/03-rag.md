# 3. Retrieval-Augmented Generation (V3 / V3.1 / V3.2)

[Home](../../README.md) | [Español](03-rag.es.md)

## Problem and concepts
Financial transactions are structured records, but fees, error codes and policies are documents. RAG retrieves relevant text and supplies it as evidence to the model without retraining it. Embeddings represent text numerically for similarity search. The LLM receives the retrieved text, not embedding vectors.

## Shared indexing
![Shared document indexing and retrieval](../diagrams/v3-rag-indexing.svg)
[PolicySearchV3.java](../../src/main/java/dev/fintech/assistant/PolicySearchV3.java) lazily reads [Markdown policies](../../src/main/resources/knowledge), splits paragraphs into chunks with source metadata and indexes them in RAM using SimpleVectorStore and an EmbeddingModel (nomic-embed-text by default). Restart to index changed files.

## Three implementations
![Manual, advisor and tool-based RAG](../diagrams/v3-rag-comparison.svg)
| Version | Retrieval owner | Timing | Trade-off |
|---|---|---|---|
| V3 | Java service | Before generation | Explicit control; more orchestration code |
| V3.1 | QuestionAnswerAdvisor | Before generation | Less boilerplate; less direct control in this implementation |
| V3.2 | LLM requests a tool; Java executes | On demand during tool loop | Flexible mixed queries; model may skip or misuse retrieval |

All three have transaction tools and separate conversation memories. V3 and V3.2 use exact error-code matching in addition to vector retrieval; V3.1 uses topK 3 and similarity threshold 0.45 directly. For other queries, manual and tool-based retrieval use the same topK and threshold; error-code queries increase topK to 10, use threshold 0 and filter exact codes. Therefore this is a comparison of orchestration, not a controlled retrieval-quality benchmark.

### V3: manual RAG
[AssistantControllerConventionalV3.java](../../src/main/java/dev/fintech/assistant/AssistantControllerConventionalV3.java) and [AssistantServiceConventionalV3.java](../../src/main/java/dev/fintech/assistant/AssistantServiceConventionalV3.java). Java calls policies.retrieve(question), builds retrievedContext and enriches the prompt before model generation. This is explicit retrieval, not keyword-based intent routing.

### V3.1: advisor-based RAG
[AssistantControllerAdvisorV3.java](../../src/main/java/dev/fintech/assistant/AssistantControllerAdvisorV3.java) and [AssistantServiceAdvisorV3.java](../../src/main/java/dev/fintech/assistant/AssistantServiceAdvisorV3.java). Spring AI encapsulates retrieval and prompt augmentation:
```java
QuestionAnswerAdvisor.builder(policies.index())
    .searchRequest(SearchRequest.builder()
        .topK(3).similarityThreshold(0.45).build())
    .build();
```
### V3.2: tool-based RAG
[AssistantControllerV3.java](../../src/main/java/dev/fintech/assistant/AssistantControllerV3.java) and [AssistantServiceV3.java](../../src/main/java/dev/fintech/assistant/AssistantServiceV3.java). Register both transaction and policy tools:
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
  -d '{"accountId":"DEMO-001","conversationId":"rag-mixed","question":"What does error code E001 in TX002 mean?"}'
```
Expected: TX002 and insufficient available balance. Try E999: it is undocumented and should require human review. Try a daily outgoing SPEI limit question: the fictional policy distinguishes 10,000 MXN per transfer and 25,000 MXN in completed outgoing transfers per day.

## Debug
In manual RAG inspect retrievedContext and enrichedPrompt; in advisor RAG step into QuestionAnswerAdvisor; in tool-based RAG break at PolicySearchV3.searchPolicies and retrieve. Inspect query, similarity results, code filtering and actual tool arguments. Break at index to see lazy initialization.

## Limits and next step
The store is transient, chunks are simple, and retrieval quality is not independently evaluated. RAG does not guarantee that the model faithfully uses its evidence. We need evaluation to measure answer quality.

[Spring AI RAG](https://docs.spring.io/spring-ai/reference/1.1/api/retrieval-augmented-generation.html)

---

[← Conversational Memory](02-chat-memory.md) | [Contents](../../README.md) | [AI Evaluation →](04-ai-evaluation.md)
