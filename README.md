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

Start with the [quick start](#quick-start) and use demo account `DEMO-001`. The five chapters follow one support question from the ledger to the final answer.

### 1. [Tool calling and structured output](docs/tutorial/01-tool-calling.md)

**What happened to TX002?**

Ask about the transaction and inspect the Java tool call. Compare its result with the final JSON. The ledger records a declined Amazon purchase for 980.90 MXN. Identify which facts the tool supplies and which response fields the service validates.

| Java | POST |
|---|---|
| [`ToolCallingService`](src/main/java/dev/fintech/assistant/toolcalling/ToolCallingService.java) | `/api/v1/assistant` |

> Now ask “And how much was it?” The tool can look up an amount once it knows which transaction to fetch. Chapter 2 adds the memory that lets the assistant connect this follow-up to TX002.

### 2. [Conversational memory](docs/tutorial/02-chat-memory.md)

**Can the assistant resolve “that purchase”?**

On the memory endpoint, ask about TX002, then ask “Which merchant was that purchase from?” Repeat only the second question with a different `conversationId`. Inspect the messages sent to the model in each case and identify the turn that supplies the missing reference.

| Java | POST |
|---|---|
| [`MemoryService`](src/main/java/dev/fintech/assistant/memory/MemoryService.java) | `/api/v2/assistant` |

> You can now identify the purchase the user means and read `E001` in its record. Where does the explanation of that code come from? In chapter 3 you will retrieve the bank policy that defines it.

### 3. [Policy retrieval with RAG](docs/tutorial/03-rag.md)

**What does error E001 on TX002 mean?**

Ask all three implementations the same question. Follow the policy passage from the index to the model. In manual RAG, find where Java adds it to the prompt. In advisor RAG, follow the search performed by `QuestionAnswerAdvisor`. In tool-based RAG, watch whether the model requests `searchPolicies`. Identify the evidence for the declined purchase and the evidence for the meaning of the code.

| Java | POST |
|---|---|
| [`ManualRagService`](src/main/java/dev/fintech/assistant/rag/ManualRagService.java) | `/api/v3/assistant` |
| [`AdvisorRagService`](src/main/java/dev/fintech/assistant/rag/AdvisorRagService.java) | `/api/v3.1/assistant` |
| [`ToolBasedRagService`](src/main/java/dev/fintech/assistant/rag/ToolBasedRagService.java) | `/api/v3.2/assistant` |

> Even with the right policy in context, the model can cite TX002 and get the amount wrong. In chapter 4 you will compare the answer with a reference and see which errors each evaluation catches.

### 4. [Evaluating answers](docs/tutorial/04-ai-evaluation.md)

**Would you catch an incorrect amount?**

Open the “latest declined purchase” case in `EvaluationDataset`. Imagine the answer cites TX002 and returns the expected review flag, but says “150 MXN.” Read the rules and predict the verdict before running the suites. The deterministic check for this case tests the ID and review flag. The hybrid judge also receives the reference with the correct amount. Each suite generates its own candidate answer.

The six REST paths retain their version identifiers. V4 and V4.1 are historical labels for the two evaluation stages in chapter 4. Both run through Maven.

**[DeterministicEvaluationTest](src/test/java/dev/fintech/assistant/evaluation/deterministic/DeterministicEvaluationTest.java)**

```bash
mvn -Dtest=DeterministicEvaluationTest \
    -DrunEvals=true test
```

**[HybridEvaluationTest](src/test/java/dev/fintech/assistant/evaluation/hybrid/HybridEvaluationTest.java)**

```bash
mvn -Dtest=HybridEvaluationTest \
    -DrunEvals=true test
```

> If the evaluation expected TX002 and the assistant returned an empty list, did it request the wrong filter or misread the result? In chapter 5 you will follow a request in Jaeger to tell those explanations apart.

### 5. [AI observability](docs/tutorial/05-observability.md)

**Where did the answer lose track of the evidence?**

Ask “What was my latest declined purchase?” on the instrumented endpoint. Using synthetic data and the tutorial’s development profile, open the trace in Jaeger. Check whether the model requested purchases with status `DECLINED`, sort order `NEWEST` and a limit of 1. Follow the tool result through to the final answer. If the amount or ID differs, identify the first step where you can observe the discrepancy.

| Java | POST |
|---|---|
| [`ObservabilityService`](src/main/java/dev/fintech/assistant/observability/ObservabilityService.java) | `/api/v5/assistant` |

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
