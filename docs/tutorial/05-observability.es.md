# Unidad 05 · AI Observability

*Investiguemos una respuesta incorrecta, desde la evaluación hasta los argumentos del modelo.*

[Inicio](../../README.es.md) | [English](05-observability.md)

## 1. Recuperemos el problema de la unidad anterior

En la [Unidad 04](04-ai-evaluation.es.md) encontramos un fallo intermitente. El cliente pregunta «¿Cuál fue mi última compra rechazada?», pero el asistente no encuentra TX002 (Amazon, $980.90 MXN). La evaluación detecta el fallo, pero no explica su causa. ¿Cómo podemos averiguar qué ocurrió?

## 2. Preparemos la observabilidad

Una traza representa una solicitud; sus spans muestran operaciones y tiempos. Las métricas agregan mediciones de múltiples solicitudes.

![Arquitectura de telemetría](../diagrams/v5-observability.svg)

[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) y [ObservabilityService.java](../../src/main/java/dev/fintech/assistant/observability/ObservabilityService.java) conservan el flujo tool-based con memoria independiente. El servicio usa ObservationRegistry para duración/resultado y MeterRegistry para contadores de salida estructurada. Spring AI instrumenta ChatClient, advisors, modelo, embeddings, vector stores y herramientas. Los beans compartidos pueden agregar métricas de varios endpoints.


Inicia Jaeger con Docker:
```bash
docker run -d --name jaeger \
  -p 127.0.0.1:16686:16686 \
  -p 127.0.0.1:4317:4317 \
  -p 127.0.0.1:4318:4318 \
  cr.jaegertracing.io/jaegertracing/jaeger:2.23.0
```
Si ya existe el contenedor usa docker start jaeger. Abre [Jaeger](http://localhost:16686). El endpoint OTLP predeterminado es http://localhost:4318/v1/traces, configurable mediante OTEL_EXPORTER_OTLP_TRACES_ENDPOINT; muestreo 100%, almacenamiento local transitorio.


Si prefieres ejecutar también el asistente en un contenedor, consulta el [laboratorio Docker](../labs/01-docker.es.md). Para esta unidad basta con iniciar el asistente según el inicio rápido.

Para inspeccionar argumentos con datos sintéticos, el proyecto ya incluye esta propiedad en application.properties:

```properties
spring.ai.tools.observations.include-content=true
```

Reinicia el asistente. El perfil [observability-dev](../../src/main/resources/application-observability-dev.properties) permite además registrar prompts y completions. No habilites contenido con datos reales; desactiva explícitamente la propiedad y el perfil al terminar. Las trazas anteriores no se eliminan.

## 3. Reproduzcamos el fallo

```bash
curl -sS -X POST http://localhost:8080/api/v5/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"docs-error-final","question":"¿Cuál fue mi última compra rechazada?"}'
```

Obtuvimos:

```json
{
  "answer": "No se encontraron compras rechazadas recientes.",
  "transactionIds": [],
  "requiresHumanReview": false
}
```

Abre Jaeger, selecciona el servicio fintech-ai-assistant y elimina cualquier filtro de Span Name. Pulsa Find Traces y abre la solicitud reciente. Expande el span del asistente, ChatClient, el modelo y search-transactions.

![Ciclo ilustrativo de una herramienta](../diagrams/v5-trace.svg)

Identifica las dos llamadas al modelo y la ejecución de la herramienta entre ellas. En una ejecución correcta observamos 4.6 s en total y 1.4 ms en la herramienta. La latencia se concentra en el modelo, pero nuestro problema es de exactitud.

![Traza real de Tool Calling](../observability/screenshots/01-tool-calling-trace.png)

**Cómo leer los spans de esta captura (2b2c464).** Una traza reúne todas las operaciones de una petición; un span es una operación individual con inicio, duración, atributos y relación con su padre. Cada fila representa un span y la barra horizontal indica cuándo ocurrió y cuánto duró. La sangría indica jerarquía, no llamadas independientes que debamos sumar.

| Span | Qué representa | Duración observada |
|---|---|---|
| http post /api/v5/assistant | Petición HTTP raíz | 4.6 s |
| fintech.ai.assistant.request | Observación personalizada del flujo Java | Casi toda la petición |
| spring_ai chat_client | Orquestación de Spring AI | Incluye los spans hijos |
| message_chat_memory | Advisor de memoria que envuelve la ejecución; no es solo tiempo de lectura de memoria | Incluye la ejecución interna |
| call | Ciclo de llamadas al modelo y herramienta | Incluye los tres hijos |
| chat qwen2.5:7b (1) | Primera llamada al modelo, que solicita la herramienta | 1.8 s |
| http post | Transporte HTTP hacia Ollama, hijo de la llamada al modelo | 1.8 s |
| tool_call search-transactions | Ejecución de la herramienta Java | 1.4 ms |
| chat qwen2.5:7b (2) | Segunda llamada al modelo para elaborar la respuesta | 2.8 s |
| http post | Transporte HTTP de la segunda llamada | 2.8 s |

En la cabecera vemos 10 spans, profundidad 7 y un servicio instrumentado. GenAI calls: 6 no significa seis invocaciones al LLM: solo vemos dos spans chat del modelo. No sumes las barras padre e hijo, pues sus tiempos se solapan.

## 4. Inspeccionemos los argumentos

Abre el span tool_call search-transactions y busca spring.ai.tool.call.arguments. En la ejecución fallida observamos:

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

![Span con argumentos incorrectos](../observability/screenshots/03-tool-calling-invalid-arguments.png)

En la captura 43f66f9, selecciona la fila tool_call search-transactions. En Details → Attributes, expande spring.ai.tool.call.arguments. El span duró 899 µs dentro de una traza de 3.6 s: una herramienta rápida puede recibir argumentos equivocados.

El estado DECLINED es correcto, pero el modelo añadió un comercio que el cliente nunca pidió. Además, sort y limit están dentro de filter. Comparemos con la estructura esperada:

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

El filtro adicional puede excluir Amazon. No registramos el resultado interno de esta ejecución, por lo que es una hipótesis respaldada por los argumentos, no una causa raíz completamente demostrada. El fallo original de la Unidad 04 tampoco quedó trazado con contenido.

## 5. Probemos nuestra hipótesis

Sin cambiar código, modelo ni dataset, usemos conversaciones nuevas y cambiemos únicamente la pregunta.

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

Repitamos también las variantes en español:

| Pregunta | Resultado observado |
|---|---|
| ¿Cuál fue mi última compra rechazada? | Incorrecto |
| ¿Cuál fue mi última compra declinada? | Incorrecto |
| Busca mi compra más reciente con estado DECLINED y tipo PURCHASE, sin filtrar por comercio. | Correcto |
| What was my last declined purchase? | Correcto (dos ejecuciones adicionales confirmadas) |

![Argumentos de la ejecución correcta](../observability/screenshots/04-tool-calling-successful-execution.png)

Esta captura corresponde a la misma traza 2b2c464 de la sección 3, ahora con el span de herramienta expandido. Compara los atributos con la captura anterior: merchant ya no aparece.

En la traza inglesa desapareció merchant, aunque sort y limit seguían anidados. El modelo recuperó TX002. La pregunta explícita en español también funcionó: no podemos concluir que el inglés sea siempre mejor.

## 6. Delimitemos el problema con otra consulta

¿Falla también una consulta documental en español?

```bash
curl -sS -X POST http://localhost:8080/api/v5/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"docs-rag-001","question":"¿Cuánto cuesta una transferencia SPEI?"}'
```

En dos ejecuciones obtuvimos una comisión de 5 MXN por envío completado y recepción gratuita. En Jaeger, expande search-policies y localiza la operación de embedding. Compárala con search-transactions: ahora recuperamos políticas, no movimientos. Una traza completa duró 3.9 s.

![Traza real de RAG mediante herramientas](../observability/screenshots/02-rag-execution-trace.png)

La traza e1a195f contiene 12 spans y dura 3.9 s. La primera llamada al modelo tarda 960 ms; search-policies, 29.8 ms, incluye un embedding de 24.6 ms y su HTTP POST de 23.1 ms. La segunda llamada al modelo tarda 2.9 s. Los spans de embedding y HTTP son hijos de la recuperación, no tiempos adicionales que sumar.

Como ejercicio adicional, prueba «¿Cuál es mi saldo actual?» con una conversación nueva. Su resultado aún no está validado.

## 7. Contrastemos trazas y métricas

Abre http://localhost:8080/actuator/metrics y busca http.server.requests, gen_ai.client.operation, spring.ai.tool, db.vector.client.operation, fintech.ai.assistant.request y fintech.ai.structured.output. Las métricas disponibles dependen de las operaciones realizadas y del proveedor. HTTP 200 y salida estructurada válida no garantizan exactitud.

## 8. ¿Qué aprendimos?

La observabilidad nos permitió identificar argumentos incorrectos y formular una hipótesis verificable. Conservaremos esta línea base para explorar validación de argumentos, prompts y evaluaciones comparativas en una futura unidad de LLM Reliability. Las pruebas son exploratorias, no una medición estadística. Jaeger usa almacenamiento transitorio; no se ha probado la caída del exportador. Solo datos sintéticos.

[Spring AI Observability](https://docs.spring.io/spring-ai/reference/1.1/observability/index.html)

[← Evaluación de IA](04-ai-evaluation.es.md) | [Índice](../../README.es.md)
