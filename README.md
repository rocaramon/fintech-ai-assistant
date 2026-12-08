# Fintech AI Assistant

**English** | [Español](README.es.md)

**A hands-on guide to Applied AI Engineering with Java and Spring AI**

![Java 21](https://img.shields.io/badge/Java-21-2563eb) ![Spring Boot 3.5.16](https://img.shields.io/badge/Spring%20Boot-3.5.16-16a34a) ![Spring AI 1.1.8](https://img.shields.io/badge/Spring%20AI-1.1.8-16a34a) ![Ollama](https://img.shields.io/badge/LLM-Ollama-475569) ![Jaeger](https://img.shields.io/badge/Tracing-Jaeger-7c3aed)

Learn to connect an LLM to Java business logic, add conversation memory, compare three RAG approaches, evaluate responses and investigate failures through traces. Each version preserves an earlier learning milestone.

The demo is a read-only financial assistant over 60 synthetic MXN transactions in two fictional accounts (DEMO-001 and DEMO-002). It cannot execute financial operations. It is intended for developers familiar with Java and Spring Boot, not for production banking.

## Architecture

![Architecture overview](docs/diagrams/architecture-overview.svg)

Java owns account selection, transaction search, arithmetic and response validation. Spring AI orchestrates model calls and tools. RAG retrieves policy passages; evaluation and telemetry serve different purposes.

## Learning path

| Chapter | Versions | What you learn |
|---|---|---|
| [1. Tool Calling & Structured Output](docs/tutorial/01-tool-calling.md) | V1 | Connect models to deterministic Java methods and validate JSON |
| [2. Conversational Memory](docs/tutorial/02-chat-memory.md) | V2 | Isolate conversational context and resolve references |
| [3. Retrieval-Augmented Generation](docs/tutorial/03-rag.md) | V3 / V3.1 / V3.2 | Index documents and compare retrieval strategies |
| [4. AI Evaluation](docs/tutorial/04-ai-evaluation.md) | V4 / V4.1 | Compare exact rules and semantic judging |
| [5. AI Observability](docs/tutorial/05-observability.md) | V5 | Inspect metrics, spans, arguments and results |

Every chapter includes a motivating problem, concepts, a diagram, implementation links, runnable exercises, debugging guidance and limitations.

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
mvn -Dtest=AssistantV3EvaluationTest -DrunEvals=true test
mvn -Dtest=AssistantV3HybridEvaluationTest -DrunEvals=true test
```

The first command runs conventional tests with a scripted provider; the other two require Ollama and downloaded models. Each evaluation suite generates its own answers. A recorded run passed 5 of 6 cases in both suites, with an intermittent failure on the latest declined purchase. Subsequent runs passed; the original root cause is unconfirmed. The evaluation chapter explains the failure and the observability chapter shows how to investigate it.

## Scope and limitations

Synthetic policies and transactions, no authentication, transient memory and vector store, and a judge using the same local model. Structural validation does not guarantee factual correctness. The project demonstrates concepts, not production-grade security or banking compliance.

[Learning log](docs/LEARNING_LOG.md) · [Source code](src/main/java/dev/fintech/assistant/) · [Tests](src/test/java/dev/fintech/assistant/)

## References

- [Spring AI 1.1 documentation](https://docs.spring.io/spring-ai/reference/1.1/)
- [Spring Boot 3.5.16](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/)
