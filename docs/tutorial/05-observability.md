# Unit 05 · AI Observability

*Understand and diagnose assistant behavior*

[Home](../../README.md) | [Español](05-observability.es.md)

## Customer use case
**Customer:** “What was my latest declined purchase?”

**Observed incorrect answer (translated):** “No recent declined purchases were found.”

**Reference:** Amazon, $980.90 MXN, TX002.

The customer sees only an incorrect answer; the engineer needs to reconstruct what happened between the request, the model and tool calls, and the final response. The original failure's root cause was not established.

## Problem and concept
Evaluation tells us that a response failed; tracing helps locate where it went wrong. A trace describes a request; spans represent operations and their timings. Metrics aggregate measurements across requests. Neither proves factual correctness.

![Telemetry architecture](../diagrams/v5-observability.svg)
## Implementation
[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) and [ObservabilityService.java](../../src/main/java/dev/fintech/assistant/observability/ObservabilityService.java) preserve the tool-based flow and independent memory. The service uses ObservationRegistry for request duration/outcome and MeterRegistry for structured-output counters. Spring AI instruments ChatClient, advisors, chat model, embeddings, vector stores and tools. Shared beans can aggregate metrics across endpoints.

## Hands-on: metrics and Jaeger
Start Jaeger with Docker:
```bash
docker run -d --name jaeger \
  -p 127.0.0.1:16686:16686 \
  -p 127.0.0.1:4317:4317 \
  -p 127.0.0.1:4318:4318 \
  cr.jaegertracing.io/jaegertracing/jaeger:2.23.0
```
If the container already exists, use docker start jaeger. Open [Jaeger](http://localhost:16686). The OTLP endpoint defaults to http://localhost:4318/v1/traces, configurable with OTEL_EXPORTER_OTLP_TRACES_ENDPOINT; sampling is 100%, local storage is transient.

```bash
curl -sS -X POST http://localhost:8080/api/v5/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"obs-tutorial-01","question":"What was my latest declined purchase?"}'
```
Open http://localhost:8080/actuator/metrics and inspect the metrics that have been emitted:
```text
http.server.requests
gen_ai.client.operation
spring.ai.tool
db.vector.client.operation
fintech.ai.assistant.request
fintech.ai.structured.output
```
For example: http://localhost:8080/actuator/metrics/fintech.ai.structured.output?tag=result:valid. Token counts depend on the provider. Request success is not factual accuracy.

## Inspect a trace
![Illustrative trace based on a locally inspected tool loop](../diagrams/v5-trace.svg)
Locate the HTTP POST trace, expand the assistant observation and ChatClient spans, then inspect model calls and the tool call. Actual spans vary by selected tool and provider. The diagram is illustrative, not a screenshot.

## Development-only content diagnostics
The [observability-dev profile](../../src/main/resources/application-observability-dev.properties) enables prompt/completion logging and tool arguments/results in traces. In IntelliJ program arguments:
```text
--spring.profiles.active=ollama,observability-dev
```
Restart and repeat with a fresh conversation ID. Inspect spring.ai.tool.call.arguments and spring.ai.tool.call.result in Jaeger. RAG response logging is configured but was not locally verified. Never enable this profile with actual customer data or in production; it affects all versions. Restart with ollama to disable it; previously recorded telemetry is not deleted.

## Case study: intermittent incorrect answer
Both evaluation suites previously failed the latest declined purchase question. A later successful trace (obs-debug-004) included filter status DECLINED, type PURCHASE, sort NEWEST and limit 1. A separate successful retrieval (obs-debug-003) returned TX002, Amazon, 980.90 MXN, DECLINED. The final response for obs-debug-004 contained TX002. The failing run had no recorded tool contents, so we cannot establish whether its arguments, retrieval or model interpretation were wrong.

To investigate recurrence: inspect actual arguments, tool results, and final response; compare against the reference; only then change logic or prompts and rerun the evals. A real Jaeger screenshot is not included here.

## Limits
Telemetry is not an evaluation. Jaeger exporter outage behavior has not been locally tested. Synthetic data only; no production security, persistence or compliance guarantees.

[Spring AI observability](https://docs.spring.io/spring-ai/reference/1.1/observability/index.html)

---

[← AI Evaluation](04-ai-evaluation.md) | [Contents](../../README.md)
