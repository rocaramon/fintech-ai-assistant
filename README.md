# Fintech AI Assistant

**English** | [Español](README.es.md)

An educational applied AI project for fintech using Java 21, Spring Boot, Spring AI and Ollama. A read-only assistant for a simulated MXN ledger with 60 transactions across two fictional accounts (DEMO-001 and DEMO-002). It does not execute financial operations.

## Architecture and evolution

| Version | Capability | Entry point |
|---|---|---|
| V1 | Tool calling and structured output | /api/v1/assistant |
| V2 | Conversation memory | /api/v2/assistant |
| V3 | Manual RAG | /api/v3/assistant |
| V3.1 | Advisor-based RAG | /api/v3.1/assistant |
| V3.2 | Tool-based RAG | /api/v3.2/assistant |
| V4 | Deterministic evaluation | AssistantV3EvaluationTest |
| V4.1 | Hybrid evaluation | AssistantV3HybridEvaluationTest |
| V5 | Observability | /api/v5/assistant |

### V1 and V2: tool calling loop

```mermaid
flowchart LR
 U[User] --> C[REST Controller]
 C --> A[ChatClient]
 A --> L[LLM]
 L -->|Tool call JSON| T[TransactionTools]
 T --> D[In-memory ledger]
 D --> T
 T -->|Evidence| L
 L --> B[BeanOutputConverter]
 B --> V[Java validation]
 V --> U
 M[Chat Memory V2+] <--> A
```

V1 is stateless. V2 adds MessageChatMemoryAdvisor, with memory scoped by account and conversation. Java resolves the account before exposing its tools and validates required output fields and account ownership of cited IDs. This does not guarantee factual accuracy.

### V3: document indexing

```mermaid
flowchart LR
 D[Markdown policies] --> C[Chunks and metadata]
 C --> E[EmbeddingModel]
 E --> S[In-memory SimpleVectorStore]
 Q[Query] --> E2[Query embedding]
 E2 --> S
 S --> R[Relevant passages]
```

### Three RAG approaches

```mermaid
flowchart TD
 Q[Question] --> M[V3: manual retrieval in Java]
 Q --> A[V3.1: QuestionAnswerAdvisor retrieval]
 Q --> L[V3.2: LLM chooses tools]
 M --> S[Vector Store]
 A --> S
 L -->|searchPolicies| S
 L -->|TransactionTools| T[Ledger]
 S --> P[Text passages]
 P --> F[LLM generates answer]
 T --> L
 L --> F
```

V3 and V3.1 retrieve context before generation. V3.2 allows the model to retrieve policy after inspecting transaction evidence. All share an index and have independent memories. The advisor uses topK 3 and threshold 0.45; manual and tool-based retrieval also apply special error-code matching. The model receives retrieved text, not embedding vectors.

## Run locally

Requires Java 21, Maven and Ollama. Open pom.xml in IntelliJ and run FintechApplication, or use:

```bash
ollama pull qwen2.5:7b
ollama pull nomic-embed-text
mvn spring-boot:run
```

The default profile is ollama. Optional variables: OLLAMA_BASE_URL, OLLAMA_CHAT_MODEL and OLLAMA_EMBEDDING_MODEL. Automatic model downloads are disabled. For OpenAI, select the openai profile and set OPENAI_API_KEY; OPENAI_CHAT_MODEL defaults to gpt-4o-mini. Questions and relevant evidence are sent to the selected provider.

```bash
curl -X POST http://localhost:8080/api/v5/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"demo-001","question":"What was my latest declined purchase?"}'
```

Expected: TX002, Amazon, MXN 980.90, declined. The latest completed HEB purchase is TX001, MXN 225.00. The ledger is generated at startup using the Monterrey snapshot date, covering the current and previous two calendar months. BigDecimal is used for arithmetic; refunds, settled income and settled expenses are tracked separately.

## Implementation walkthrough

- V1: inspect AssistantService.ask and TransactionTools to follow tool schemas, JSON arguments, Java execution and structured output.
- V2: inspect AssistantServiceV2 and the account/conversation memory key.
- V3: inspect AssistantServiceConventionalV3 for documents, retrievedContext and enrichedPrompt.
- V3.1: inspect AssistantServiceAdvisorV3 and QuestionAnswerAdvisor.
- V3.2: inspect AssistantServiceV3.ask, PolicySearchV3.index and searchPolicies. Ask about the latest declined purchase and then its error code. The model can make successive tool calls. The index is lazily built in RAM from Markdown paragraphs with source metadata. Restart to index changed files. Memory holds up to 20 messages; invalid model output may enter memory before validation.
- Try a daily SPEI limit question on both accounts. The fictional policy distinguishes MXN 10,000 per transfer and MXN 25,000 in completed outgoing transfers per day.

## V4: deterministic evaluations

```bash
mvn -Dtest=AssistantV3EvaluationTest -DrunEvals=true test
```

Six cases cover SPEI fees, known and unknown error codes, exact transaction lookup, latest declined purchase and a mixed transaction/policy question. Java checks expected text fragments, transaction IDs and human-review flags. It does not assess the entire meaning.

## V4.1: hybrid evaluations

```bash
mvn -Dtest=AssistantV3HybridEvaluationTest -DrunEvals=true test
```

Both suites share EvaluationDataset. V4.1 checks exact IDs, review flag and nonempty output, plus semantic correctness against a reference using LlmJudge. The judge has no memory or tools and uses the same local Qwen model. It is not an independent judge or a retrieval/faithfulness evaluation.

```mermaid
flowchart LR
 D[EvaluationDataset] --> A[V3.2 assistant]
 A --> R[Candidate answer]
 R --> J[Java rules]
 R --> L[LLM judge V4.1]
 D --> L
 J --> H[Hybrid result]
 L --> H
```

Run either class in IntelliJ with VM option -DrunEvals=true. Breakpoints: LlmJudge.evaluate and the rules calculation. Reports separate rule, semantic, hybrid and execution-error results. Local runs have shown 5/6 and subsequent passing runs; the intermittent failure has not been diagnosed. Each suite generates independent answers.

## V5: observability

V5 preserves the tool-based flow with independent memory and adds a custom request observation and structured-output counter. Spring AI supplies native observations for ChatClient, advisors, chat models, embeddings, vector stores and tools. Shared beans can aggregate metrics across versions.

```mermaid
flowchart LR
 A[Spring Boot / Spring AI] --> M[Micrometer Observation]
 M --> O[OpenTelemetry]
 O -->|OTLP| J[Jaeger]
 M --> R[MeterRegistry]
 R --> E[Actuator Metrics]
```

### Metrics

Inspect /actuator/metrics and the following metric names when emitted:

- http.server.requests
- gen_ai.client.operation
- spring.ai.tool
- db.vector.client.operation
- fintech.ai.assistant.request
- fintech.ai.structured.output (filter with ?tag=result:valid)

Token counts depend on provider-reported usage. Structured validity and request success do not establish factual correctness.

### Local tracing with Jaeger

```bash
docker run -d --name jaeger \
  -p 127.0.0.1:16686:16686 \
  -p 127.0.0.1:4317:4317 \
  -p 127.0.0.1:4318:4318 \
  cr.jaegertracing.io/jaegertracing/jaeger:2.23.0
```

Open http://localhost:16686 after sending a V5 request. The default OTLP endpoint is http://localhost:4318/v1/traces, configurable through OTEL_EXPORTER_OTLP_TRACES_ENDPOINT. Local sampling is 100%; Jaeger storage is transient. Local traces have been inspected successfully.

```mermaid
flowchart TD
 H[HTTP request] --> O[Custom assistant observation]
 O --> C[ChatClient]
 C --> M[Memory advisor]
 M --> L[First model call]
 M --> T[Tool call]
 M --> F[Second model call]
 T -.-> R[Optional policy retrieval / embeddings]
```

This is an illustrative trace path; actual spans depend on tool selection and provider instrumentation.

### Development-only diagnostics

Activate ollama,observability-dev using IntelliJ program arguments:

```text
--spring.profiles.active=ollama,observability-dev
```

Restart and use a fresh conversation. Inspect spring.ai.tool.call.arguments and spring.ai.tool.call.result in Jaeger. Prompts and completions are logged; RAG response logging is configured but has not been locally verified. Tool content and profile activation have been verified. Never enable this profile with real customer data or in production. It affects all versions. Restart with ollama to disable it; previously collected telemetry is not deleted.

## Verification and limitations

Run `mvn verify` for conventional tests with a scripted provider, no model weights or credentials required. TransactionToolsTest uses a fixed clock; AssistantApiTest covers request validation, tool execution and structured output through MockMvc.

This is a learning project, not a production banking system. Accounts are selectable without authentication, data and policies are synthetic, memory and vector storage are transient, and the local judge shares the assistant model. Intermittent incorrect answers were observed and later passed without business logic changes. Root cause remains unknown. Jaeger is outside the functional path; exporter outage behavior has not been tested locally.

## References

- [Spring AI tool calling](https://docs.spring.io/spring-ai/reference/1.1/api/tools.html)
- [Spring Boot 3.5.16](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/)
