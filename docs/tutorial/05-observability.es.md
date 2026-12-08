# Unidad 05 · AI Observability

*Comprender y diagnosticar el comportamiento del asistente*

[Inicio](../../README.es.md) | [English](05-observability.md)

## Caso de uso
**Cliente:** «¿Cuál fue mi última compra rechazada?»

**Respuesta incorrecta observada:** «No se encontraron compras rechazadas recientes.»

**Referencia:** Amazon, $980.90 MXN, TX002.

El cliente solo ve una respuesta equivocada; el ingeniero necesita reconstruir qué ocurrió entre la solicitud, las llamadas al modelo y a las herramientas, y la respuesta final. La causa del fallo original no se confirmó.

## Problema y concepto
La evaluación indica que una respuesta falló; las trazas ayudan a localizar dónde. Una traza describe una solicitud; los spans representan operaciones y tiempos. Las métricas agregan mediciones entre solicitudes. Ninguno demuestra exactitud factual.

![Arquitectura de telemetría](../diagrams/v5-observability.svg)
## Implementación
[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) y [ObservabilityService.java](../../src/main/java/dev/fintech/assistant/observability/ObservabilityService.java) conservan el flujo tool-based con memoria independiente. El servicio usa ObservationRegistry para duración/resultado y MeterRegistry para contadores de salida estructurada. Spring AI instrumenta ChatClient, advisors, modelo, embeddings, vector stores y herramientas. Los beans compartidos pueden agregar métricas de varios endpoints.

## Práctica: métricas y Jaeger
Inicia Jaeger con Docker:
```bash
docker run -d --name jaeger \
  -p 127.0.0.1:16686:16686 \
  -p 127.0.0.1:4317:4317 \
  -p 127.0.0.1:4318:4318 \
  cr.jaegertracing.io/jaegertracing/jaeger:2.23.0
```
Si ya existe el contenedor usa docker start jaeger. Abre [Jaeger](http://localhost:16686). El endpoint OTLP predeterminado es http://localhost:4318/v1/traces, configurable mediante OTEL_EXPORTER_OTLP_TRACES_ENDPOINT; muestreo 100%, almacenamiento local transitorio.

```bash
curl -sS -X POST http://localhost:8080/api/v5/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"obs-tutorial-01","question":"¿Cuál fue mi última compra rechazada?"}'
```
Abre http://localhost:8080/actuator/metrics e inspecciona métricas emitidas:
```text
http.server.requests
gen_ai.client.operation
spring.ai.tool
db.vector.client.operation
fintech.ai.assistant.request
fintech.ai.structured.output
```
Ejemplo: http://localhost:8080/actuator/metrics/fintech.ai.structured.output?tag=result:valid. Los tokens dependen del proveedor. Una petición exitosa no implica exactitud factual.

## Inspeccionar una traza
![Traza ilustrativa basada en el ciclo inspeccionado localmente](../diagrams/v5-trace.svg)
Localiza la traza HTTP POST, expande la observación del asistente y los spans de ChatClient, e inspecciona llamadas al modelo y herramienta. Los spans varían según herramienta y proveedor. El diagrama es ilustrativo, no una captura.

## Diagnóstico de contenido solo en desarrollo
El [perfil observability-dev](../../src/main/resources/application-observability-dev.properties) habilita logs de prompts/completions y argumentos/resultados de herramientas en trazas. En Program arguments de IntelliJ:
```text
--spring.profiles.active=ollama,observability-dev
```
Reinicia y repite con un conversationId nuevo. Inspecciona spring.ai.tool.call.arguments y spring.ai.tool.call.result en Jaeger. El logging de resultados RAG está configurado pero no se verificó localmente. Nunca actives este perfil con datos reales ni en producción; afecta todas las versiones. Reinicia con ollama para desactivarlo; la telemetría previa no se elimina.

## Caso práctico: respuesta incorrecta intermitente
Ambas suites fallaron anteriormente al preguntar por la última compra rechazada. Una traza posterior correcta (obs-debug-004) incluyó filtro DECLINED, tipo PURCHASE, orden NEWEST y límite 1. Otra recuperación correcta (obs-debug-003) devolvió TX002, Amazon, 980.90 MXN, DECLINED. La respuesta final de obs-debug-004 contenía TX002. No registramos contenidos de herramientas en la ejecución fallida, así que no podemos determinar si fallaron argumentos, recuperación o interpretación del modelo.

Para investigar una recurrencia: inspecciona argumentos reales, resultados y respuesta final; compara con la referencia; solo entonces cambia lógica o prompts y repite evals. No se incluye aquí una captura auténtica de Jaeger.

## Limitaciones
La telemetría no es evaluación. No se probó localmente la caída del exportador de Jaeger. Solo datos sintéticos; sin garantías de seguridad, persistencia o cumplimiento productivos.

[Spring AI Observability](https://docs.spring.io/spring-ai/reference/1.1/observability/index.html)

---

[← Evaluación de IA](04-ai-evaluation.es.md) | [Índice](../../README.es.md)
