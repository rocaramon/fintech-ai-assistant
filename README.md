# Fintech AI Assistant

**English** | [Español](README.es.md)

**Building a conversational banking assistant with Java and Spring AI**

![Java 21](https://img.shields.io/badge/Java-21-2563eb) ![Spring Boot 3.5.16](https://img.shields.io/badge/Spring%20Boot-3.5.16-16a34a) ![Spring AI 1.1.8](https://img.shields.io/badge/Spring%20AI-1.1.8-16a34a) ![Ollama](https://img.shields.io/badge/LLM-Ollama-475569) ![Jaeger](https://img.shields.io/badge/Tracing-Jaeger-7c3aed)

A customer should not need internal transaction IDs or menu navigation to ask about their account. This project builds a conversational banking assistant for looking up purchases, understanding transaction issues and consulting bank policies in natural language.

This is a hands-on Applied AI Engineering tutorial: each unit introduces a capability or addresses a quality problem. The read-only demo uses 60 synthetic MXN transactions in two fictional accounts (DEMO-001 and DEMO-002) and cannot execute financial operations. The interface below illustrates the product experience. This repository implements the REST API; the working React and TypeScript frontend is available in the companion [Fintech AI Assistant UI](https://github.com/rocaramon/fintech-ai-assistant-ui).

## A conversation with the bank

![Annotated banking conversation: tool calling, memory and RAG](docs/diagrams/banking-conversation-en.svg)

*Illustrative expected answers based on DEMO-001 synthetic transactions and policies, not an actual execution screenshot. Reproduce each capability using the corresponding unit's endpoint.*

[01 · Tool Calling](docs/tutorial/01-tool-calling.md) · [02 · Conversational Memory](docs/tutorial/02-chat-memory.md) · [03 · RAG](docs/tutorial/03-rag.md)

## Architecture

![Architecture overview](docs/diagrams/architecture-overview.svg)

Java owns account selection, transaction search, arithmetic and response validation. Spring AI orchestrates model calls and tools. RAG retrieves policy passages; evaluation and telemetry serve different purposes.

## Learning path · Follow along

Begin with the [quick start](#quick-start) and use account DEMO-001. The first three units build customer-facing capabilities; the final two address quality and diagnostics. Unit numbers describe the learning sequence, not software versions.

### Stage 1 · Build the assistant

#### Unit 01 · [Tool Calling & Structured Output](docs/tutorial/01-tool-calling.md)
*Connect the model to customer data.*

**How much were my latest purchases at HEB and Costco?** Start with a single lookup, then combine two merchants. Inspect the `searchTransactions` calls, arguments and structured response. Expected: HEB $225.00 and Costco $2,100.50 MXN.

[`ToolCallingService`](src/main/java/dev/fintech/assistant/toolcalling/ToolCallingService.java) · POST `/api/v1/assistant`

#### Unit 02 · [Conversational Memory](docs/tutorial/02-chat-memory.md)
*Preserve conversational context.*

**And the previous one at Costco?** Repeat the initial query on the memory endpoint and use the same conversation ID for the follow-up. Expected: $2,122.43 MXN. Also isolate the memory test by asking about Costco alone and then “And the previous one?”, comparing with a fresh conversation. Memory does not replace transaction lookup.

[`MemoryService`](src/main/java/dev/fintech/assistant/memory/MemoryService.java) · POST `/api/v2/assistant`

#### Unit 03 · [Retrieval-Augmented Generation (RAG)](docs/tutorial/03-rag.md)
*Bring bank-specific knowledge into the model.*

**How much does it cost to send a SPEI?** Compare three policy retrieval approaches. Expected: $5 MXN per completed outgoing transfer. Then ask **What was my latest declined purchase and why was it declined?** Tool-based RAG can retrieve the Amazon purchase ($980.90 MXN, E001) and consult the error-code catalog: insufficient available balance.

| Implementation | POST |
|---|---|
| [Manual RAG](src/main/java/dev/fintech/assistant/rag/ManualRagService.java) | `/api/v3/assistant` |
| [Advisor RAG](src/main/java/dev/fintech/assistant/rag/AdvisorRagService.java) | `/api/v3.1/assistant` |
| [Tool-based RAG](src/main/java/dev/fintech/assistant/rag/ToolBasedRagService.java) | `/api/v3.2/assistant` |

### Stage 2 · Evaluate and diagnose

#### Unit 04 · [AI Evaluation](docs/tutorial/04-ai-evaluation.md)
*Validate answer quality.*

**How do we know the answer is correct?** If the assistant identifies the declined purchase but reports $150 MXN, a rule checking only ID and review flag may pass. Compare deterministic evaluation with hybrid evaluation, which also compares the answer text against the reference.

[`DeterministicEvaluationTest`](src/test/java/dev/fintech/assistant/evaluation/deterministic/DeterministicEvaluationTest.java) · [`HybridEvaluationTest`](src/test/java/dev/fintech/assistant/evaluation/hybrid/HybridEvaluationTest.java)

```bash
mvn -Dtest=DeterministicEvaluationTest -DrunEvals=true test
mvn -Dtest=HybridEvaluationTest -DrunEvals=true test
```

V4 and V4.1 are historical evaluation milestone labels, not REST endpoints.

#### Unit 05 · [AI Observability](docs/tutorial/05-observability.md)
*Understand and diagnose assistant behavior.*

**Why did it fail to find my latest declined purchase?** Investigate the intermittent failure observed during evaluation: compare actual tool arguments, tool results and final output in Jaeger. We reproduced the failure and identified an incorrect merchant filter; the original root cause remains unconfirmed.

[`ObservabilityService`](src/main/java/dev/fintech/assistant/observability/ObservabilityService.java) · POST `/api/v5/assistant`

## Engineering Labs

[Lab 01 · Docker & Containerization](docs/labs/01-docker.md)

Optional infrastructure lab, separate from the main Applied AI learning path.

## Repository structure

```text
fintech-ai-assistant/
├── README.md / README.es.md
├── pom.xml
├── docs/
│   ├── tutorial/      # Five bilingual chapters
│   ├── diagrams/      # SVG diagrams
│   └── LEARNING_LOG.md
└── src/
    ├── main/java/dev/fintech/assistant/
    │   ├── FintechApplication.java
    │   ├── api/                  AssistantController, AssistantRequest
    │   ├── toolcalling/          ToolCallingService
    │   ├── memory/               MemoryService
    │   ├── rag/                  ManualRagService, AdvisorRagService, ToolBasedRagService
    │   ├── observability/        ObservabilityService
    │   └── shared/               model/, ledger/, knowledge/
    ├── main/resources/knowledge/
    └── test/java/dev/fintech/assistant/
        ├── unit/
        ├── integration/
        └── evaluation/           EvaluationDataset, deterministic/, hybrid/
```

AI implementations remain separate for easy comparison. Shared components include [`DemoLedger`](src/main/java/dev/fintech/assistant/shared/ledger/DemoLedger.java), [`TransactionTools`](src/main/java/dev/fintech/assistant/shared/ledger/TransactionTools.java) and [`PolicySearch`](src/main/java/dev/fintech/assistant/shared/knowledge/PolicySearch.java). Both evaluation suites reuse [`EvaluationDataset`](src/test/java/dev/fintech/assistant/evaluation/EvaluationDataset.java) and test the tool-based RAG implementation. The semantic judge lives in [`LlmJudge`](src/test/java/dev/fintech/assistant/evaluation/hybrid/LlmJudge.java).

## Quick start

Install Java 21, Maven, Git and Ollama. Start Ollama if it is not already running. Docker is only needed for the Jaeger exercise.

```bash
git clone https://github.com/rocaramon/fintech-ai-assistant.git
cd fintech-ai-assistant
ollama pull qwen2.5:7b
ollama pull nomic-embed-text
mvn spring-boot:run
```

Alternatively, open pom.xml in IntelliJ IDEA and run [FintechApplication](src/main/java/dev/fintech/assistant/FintechApplication.java).

```bash
curl -sS -X POST http://localhost:8080/api/v1/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"tutorial-01","question":"What was my last completed purchase at HEB?"}'
```

Example expected response (wording may vary):

```json
{
  "answer": "Your last completed purchase at HEB was 225 MXN.",
  "transactionIds": [
    "TX001"
  ],
  "requiresHumanReview": false
}
```

The default profile is ollama. Set OLLAMA_BASE_URL, OLLAMA_CHAT_MODEL or OLLAMA_EMBEDDING_MODEL to override local settings. Automatic model downloads are disabled. For OpenAI, use the openai profile with OPENAI_API_KEY; OPENAI_CHAT_MODEL defaults to gpt-4o-mini. Questions and relevant evidence go to the selected provider. Never commit credentials.

## Compare three RAG implementations

![RAG comparison](docs/diagrams/v3-rag-comparison.svg)

See the [RAG chapter](docs/tutorial/03-rag.md) for the shared index, retrieval differences and reproducible exercises.

## Evaluation and troubleshooting

```bash
mvn verify
mvn -Dtest=DeterministicEvaluationTest -DrunEvals=true test
mvn -Dtest=HybridEvaluationTest -DrunEvals=true test
```

The first command runs conventional tests with a scripted provider; the other two require Ollama and downloaded models. Each evaluation suite generates its own answers. A recorded run passed 5 of 6 cases in both suites, with an intermittent failure on the latest declined purchase. Subsequent runs passed; the original root cause is unconfirmed. The evaluation chapter explains the failure and the observability chapter shows how to investigate it.

## Scope and limitations

Synthetic policies and transactions, no authentication, transient memory and vector store, and a judge using the same local model. Structural validation does not guarantee factual correctness. The project demonstrates concepts, not production-grade security or banking compliance.

[Learning log](docs/LEARNING_LOG.md) · [Source code](src/main/java/dev/fintech/assistant/) · [Tests](src/test/java/dev/fintech/assistant/)

## Related projects

| Project | Responsibility |
|---|---|
| [Fintech AI Assistant](https://github.com/rocaramon/fintech-ai-assistant) | Java + Spring AI backend: tool calling, memory, RAG, evaluation and observability. |
| [Fintech AI Assistant UI](https://github.com/rocaramon/fintech-ai-assistant-ui) | React + TypeScript frontend: components, state, REST integration and testing. A 60-minute lab. |

## References

- [Spring AI 1.1 documentation](https://docs.spring.io/spring-ai/reference/1.1/)
- [Spring Boot 3.5.16](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/)
