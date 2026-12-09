# Unit 05 · AI Observability

*Investigate an incorrect answer, from evaluation to model-generated arguments.*

[Home](../../README.md) | [Español](05-observability.es.md)

## 1. Revisit the problem

In [Unit 04](04-ai-evaluation.md), we found an intermittent failure. The customer asks “¿Cuál fue mi última compra rechazada?” (What was my last declined purchase?), but the assistant misses TX002 (Amazon, MXN 980.90). Evaluation detects the failure but does not explain it. How can we find out what happened?

## 2. Prepare observability

A trace represents a request; its spans show operations and timings. Metrics aggregate measurements across requests.

![Telemetry architecture](../diagrams/v5-observability.svg)

[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) and [ObservabilityService.java](../../src/main/java/dev/fintech/assistant/observability/ObservabilityService.java) preserve the tool-based flow and independent memory. The service uses ObservationRegistry for request duration/outcome and MeterRegistry for structured-output counters. Spring AI instruments ChatClient, advisors, chat model, embeddings, vector stores and tools. Shared beans can aggregate metrics across endpoints.


Start Jaeger with Docker:
```bash
docker run -d --name jaeger \
  -p 127.0.0.1:16686:16686 \
  -p 127.0.0.1:4317:4317 \
  -p 127.0.0.1:4318:4318 \
  cr.jaegertracing.io/jaegertracing/jaeger:2.23.0
```
If the container already exists, use docker start jaeger. Open [Jaeger](http://localhost:16686). The OTLP endpoint defaults to http://localhost:4318/v1/traces, configurable with OTEL_EXPORTER_OTLP_TRACES_ENDPOINT; sampling is 100%, local storage is transient.


To containerize the assistant as well, follow the [Docker lab](../labs/01-docker.md). For this unit, the quick-start application is sufficient.

To inspect arguments using synthetic data, the project already includes this property in application.properties:

```properties
spring.ai.tools.observations.include-content=true
```

Restart the assistant. The [observability-dev profile](../../src/main/resources/application-observability-dev.properties) additionally enables prompt and completion logging. Never capture real customer content; explicitly disable the property and profile afterward. Existing telemetry is not deleted.

## 3. Reproduce the failure

```bash
curl -sS -X POST http://localhost:8080/api/v5/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"docs-error-final","question":"¿Cuál fue mi última compra rechazada?"}'
```

We obtained:

```json
{
  "answer": "No se encontraron compras rechazadas recientes.",
  "transactionIds": [],
  "requiresHumanReview": false
}
```

Open Jaeger, select fintech-ai-assistant and clear any Span Name filter. Click Find Traces and open the recent request. Expand the assistant, ChatClient, model and search-transactions spans.

![Illustrative tool loop](../diagrams/v5-trace.svg)

Identify the two model calls and the tool execution between them. In a successful execution we observed 4.6 s overall and 1.4 ms for the tool. Most latency is in the model, but our problem is accuracy.

![Actual tool-calling trace](../observability/screenshots/01-tool-calling-trace.png)

**How to read the spans in this screenshot (2b2c464).** A trace groups the operations of one request; a span is an individual operation with a start, duration, attributes and parent relationship. Each row represents a span, and its horizontal bar shows when it ran and how long it lasted. Indentation indicates hierarchy, not independent durations to add together.

| Span | What it represents | Observed duration |
|---|---|---|
| http post /api/v5/assistant | Root HTTP request | 4.6 s |
| fintech.ai.assistant.request | Custom Java workflow observation | Nearly the entire request |
| spring_ai chat_client | Spring AI orchestration | Includes child spans |
| message_chat_memory | Memory advisor wrapping execution; not just memory lookup time | Includes inner execution |
| call | Model and tool execution loop | Includes three children |
| chat qwen2.5:7b (1) | First model call requesting the tool | 1.8 s |
| http post | HTTP transport to Ollama, child of model call | 1.8 s |
| tool_call search-transactions | Java tool execution | 1.4 ms |
| chat qwen2.5:7b (2) | Second model call to formulate the answer | 2.8 s |
| http post | HTTP transport for the second call | 2.8 s |

The header shows 10 spans, depth 7 and one instrumented service. GenAI calls: 6 does not mean six LLM invocations: only two model chat spans are visible. Do not add parent and child durations because they overlap.

## 4. Inspect the arguments

Open the tool_call search-transactions span and locate spring.ai.tool.call.arguments. In the failing execution we observed:

```json
{
  "filter": {
    "limit": 1,
    "merchant": "RECHAZADA",
    "sort": "NEWEST",
    "status": "DECLINED",
    "type": "PURCHASE"
  }
}
```

![Span with incorrect arguments](../observability/screenshots/03-tool-calling-invalid-arguments.png)

In screenshot 43f66f9, select the tool_call search-transactions row. Under Details → Attributes, expand spring.ai.tool.call.arguments. The span took 899 µs within a 3.6 s trace: a fast tool can still receive incorrect arguments.

DECLINED is correct, but the model added a merchant the customer never requested. It also nested sort and limit inside filter. Compare the expected structure:

```json
{
  "filter": {
    "status": "DECLINED",
    "type": "PURCHASE"
  },
  "sort": "NEWEST",
  "limit": 1
}
```

The additional filter may exclude Amazon. We did not capture the internal tool result for this run, so this is an evidence-backed hypothesis, not a fully established root cause. The original Unit 04 failure also lacked content traces.

## 5. Test our hypothesis

Keep code, model and dataset unchanged. Use fresh conversations and vary only the question.

```bash
curl -sS -X POST http://localhost:8080/api/v5/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"docs-tool-001","question":"What was my last declined purchase?"}'
```


```json
{
  "answer": "Your last declined purchase was on 2026-12-08 for $980.90 MXN at Amazon due to error code E001.",
  "transactionIds": [
    "TX002"
  ],
  "requiresHumanReview": false
}
```

Try the Spanish variants too:

| Question | Observed result |
|---|---|
| ¿Cuál fue mi última compra rechazada? | Incorrect |
| ¿Cuál fue mi última compra declinada? | Incorrect |
| Busca mi compra más reciente con estado DECLINED y tipo PURCHASE, sin filtrar por comercio. | Correct |
| What was my last declined purchase? | Correct (two additional executions confirmed) |

![Arguments from the successful execution](../observability/screenshots/04-tool-calling-successful-execution.png)

This screenshot shows the same trace 2b2c464 from section 3, now with the tool span expanded. Compare its attributes with the previous screenshot: merchant is absent.

The English trace omitted merchant, but sort and limit remained nested. The model retrieved TX002. The explicit Spanish question also worked: we cannot conclude English is always better.

## 6. Narrow the problem with another query

Does a Spanish policy query also fail?

```bash
curl -sS -X POST http://localhost:8080/api/v5/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"docs-rag-001","question":"¿Cuánto cuesta una transferencia SPEI?"}'
```

Two executions returned the MXN 5 fee for completed outgoing transfers and free incoming transfers. In Jaeger, expand search-policies and locate the embedding operation. Compare with search-transactions: we now retrieve policies rather than transactions. One complete trace lasted 3.9 s.

![Actual tool-based RAG trace](../observability/screenshots/02-rag-execution-trace.png)

Trace e1a195f contains 12 spans and lasts 3.9 s. The first model call takes 960 ms; search-policies takes 29.8 ms, including a 24.6 ms embedding and its 23.1 ms HTTP POST. The second model call takes 2.9 s. Embedding and HTTP spans are nested retrieval operations, not additional durations to add.

As an additional exercise, ask “¿Cuál es mi saldo actual?” (What is my current balance?) in a fresh conversation. Its result has not yet been validated.

## 7. Compare traces and metrics

Open http://localhost:8080/actuator/metrics and look for http.server.requests, gen_ai.client.operation, spring.ai.tool, db.vector.client.operation, fintech.ai.assistant.request and fintech.ai.structured.output. Available metrics depend on executed operations and provider. HTTP 200 and valid structured output do not guarantee accuracy.

## 8. What did we learn?

Observability exposed incorrect arguments and helped us formulate a testable hypothesis. Preserve this baseline for a future LLM Reliability unit exploring argument validation, prompts and comparative evaluation. These are exploratory tests, not statistical measurements. Jaeger storage is transient; exporter outage behavior is untested. Synthetic data only.

[Spring AI Observability](https://docs.spring.io/spring-ai/reference/1.1/observability/index.html)

[← AI Evaluation](04-ai-evaluation.md) | [Contents](../../README.md)
