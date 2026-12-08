# Fintech AI Assistant

**English** | [Español](README.es.md)

**A hands-on guide to Applied AI Engineering with Java and Spring AI**

![Java 21](https://img.shields.io/badge/Java-21-2563eb) ![Spring Boot 3.5.16](https://img.shields.io/badge/Spring%20Boot-3.5.16-16a34a) ![Spring AI 1.1.8](https://img.shields.io/badge/Spring%20AI-1.1.8-16a34a) ![Ollama](https://img.shields.io/badge/LLM-Ollama-475569) ![Jaeger](https://img.shields.io/badge/Tracing-Jaeger-7c3aed)

Learn to connect an LLM to Java business logic, add conversation memory, compare three RAG approaches, evaluate responses and investigate failures through traces. Each chapter introduces a concept and preserves its implementation so you can compare approaches.

The demo is a read-only financial assistant over 60 synthetic MXN transactions in two fictional accounts (DEMO-001 and DEMO-002). It cannot execute financial operations. It is intended for developers familiar with Java and Spring Boot, not for production banking.

## Architecture

![Architecture overview](docs/diagrams/architecture-overview.svg)

Java owns account selection, transaction search, arithmetic and response validation. Spring AI orchestrates model calls and tools. RAG retrieves policy passages; evaluation and telemetry serve different purposes.

## Learning path

Five chapters, six implementations accessible through REST, and two evaluation suites. Chapter numbers indicate the learning sequence; version identifiers in endpoint paths are retained to compare implementations. V4 and V4.1 are historical evaluation milestone labels, not API versions.

| Chapter and concept | Java implementation | POST endpoint or Maven command | What you learn |
|---|---|---|---|
| [01 · Tool Calling & Structured Output](docs/tutorial/01-tool-calling.md) | [`ToolCallingService`](src/main/java/dev/fintech/assistant/toolcalling/ToolCallingService.java) | `/api/v1/assistant` | Connect an LLM to Java tools and validate structured output. |
| [02 · Conversational Memory](docs/tutorial/02-chat-memory.md) | [`MemoryService`](src/main/java/dev/fintech/assistant/memory/MemoryService.java) | `/api/v2/assistant` | Maintain isolated conversational context. |
| [03 · RAG: manual retrieval](docs/tutorial/03-rag.md) | [`ManualRagService`](src/main/java/dev/fintech/assistant/rag/ManualRagService.java) | `/api/v3/assistant` | Retrieve policy passages explicitly before calling the LLM. |
| [03 · RAG: Advisor](docs/tutorial/03-rag.md) | [`AdvisorRagService`](src/main/java/dev/fintech/assistant/rag/AdvisorRagService.java) | `/api/v3.1/assistant` | Delegate retrieval and augmentation to a Spring AI Advisor. |
| [03 · RAG: tool-based retrieval](docs/tutorial/03-rag.md) | [`ToolBasedRagService`](src/main/java/dev/fintech/assistant/rag/ToolBasedRagService.java) | `/api/v3.2/assistant` | Let the LLM request policy retrieval as a tool. |
| [04 · Deterministic Evaluation](docs/tutorial/04-ai-evaluation.md) | [`DeterministicEvaluationTest`](src/test/java/dev/fintech/assistant/evaluation/deterministic/DeterministicEvaluationTest.java) | `mvn -Dtest=DeterministicEvaluationTest -DrunEvals=true test` | Check expected answers, evidence and review flags with rules. |
| [04 · Hybrid Evaluation / LLM-as-a-Judge](docs/tutorial/04-ai-evaluation.md) | [`HybridEvaluationTest`](src/test/java/dev/fintech/assistant/evaluation/hybrid/HybridEvaluationTest.java) | `mvn -Dtest=HybridEvaluationTest -DrunEvals=true test` | Combine deterministic checks with semantic judgment. |
| [05 · AI Observability](docs/tutorial/05-observability.md) | [`ObservabilityService`](src/main/java/dev/fintech/assistant/observability/ObservabilityService.java) | `/api/v5/assistant` | Inspect metrics, traces and model/tool interactions. |

Every chapter includes a motivating problem, concepts, diagrams, implementation links, runnable exercises, debugging guidance and limitations.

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

## References

- [Spring AI 1.1 documentation](https://docs.spring.io/spring-ai/reference/1.1/)
- [Spring Boot 3.5.16](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/)
