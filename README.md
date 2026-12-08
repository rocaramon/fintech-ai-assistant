# Fintech AI Assistant

Ask one question in English or Spanish about a simulated MXN ledger. Spring AI exposes three read-only transaction tools to the configured chat model. The application keeps 60 transactions in memory and accepts independent questions at `POST /api/v1/assistant`. The required `accountId` selects one of two fictional accounts, DEMO-001 and DEMO-002, with 30 transactions each. The backend resolves the account before calling the model and supplies tools bound to its immutable ledger. Either demo account can be selected by any caller. V1 ignores conversation history. V2 and V3 use independent conversation memories.

## Run locally

Open `pom.xml` in IntelliJ IDEA. Select JDK 21 for the project and Maven runner, reload Maven, and run `dev.fintech.assistant.FintechApplication`. From a terminal with Java 21 selected, run `mvn spring-boot:run`.

The default profile, `ollama`, expects a running Ollama service at `http://localhost:11434` with a tool-capable model already available. The default model is `qwen2.5:7b`. Set `OLLAMA_BASE_URL` and `OLLAMA_CHAT_MODEL` to use an existing deployment. Automatic model downloads are disabled.

To use OpenAI, select the `openai` Spring profile and set `OPENAI_API_KEY` in the run environment. Optionally set `OPENAI_CHAT_MODEL` (default `gpt-4o-mini`). Questions and matching transaction evidence are sent to the selected provider.

## Try it in Postman

Send a POST to `http://localhost:8080/api/v1/assistant` with **Body → raw → JSON**.

```json
{
  "accountId": "DEMO-001",
  "conversationId": "demo-001",
  "question": "¿Cuándo hice mi última compra en HEB?"
}
```

The newest completed HEB purchase is TX001 for MXN 225.00 at HEB Centro on the snapshot date. Check the answer and its transaction IDs against that fixture. For a summary, try “How much did I receive via SPEI?” The two incoming transfers for DEMO-001 total MXN 3,021.93.

## Read the implementation

Start with `AssistantService.ask`. Its system prompt supplies the snapshot date, accounting rules and evidence instructions. Spring AI derives tool schemas from `TransactionTools` and makes them available through `ChatClient`. The model can request a tool by name and supply JSON arguments. Spring AI invokes the Java method and passes its result back to the model. V1 reads the final text and uses `BeanOutputConverter` to parse the structured response. The service checks required fields and verifies that cited IDs belong to the selected account. Model selection of filters and factual accuracy of the final prose require evaluation with a real model.

`DemoLedger` generates the same history for a given startup date in America/Monterrey, covering the current calendar month and the two preceding months. A running instance keeps this snapshot. Completed purchases, outgoing SPEI transfers and cash withdrawals count as expenses. Completed deposits and incoming SPEI transfers count as income. Refunds have a separate total. Declined and pending amounts only contribute to the face value of matching records. All arithmetic uses BigDecimal, and averages are rounded half up to cents.

## Verify

Run `mvn verify` with Java 21 to compile, test and package the executable JAR. `TransactionToolsTest` uses a fixed clock. `AssistantApiTest` boots the Ollama profile, calls the endpoint through MockMvc and scripts the provider response on a loopback HTTP server. Its assertions cover tool registration, execution, return of ledger evidence, structured output and request validation. These tests run without model weights or API credentials.

Spring references: [Tool calling](https://docs.spring.io/spring-ai/reference/1.1/api/tools.html) and [Spring Boot 3.5.16 release](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/).

## V3 · Tres variantes RAG

POST `/api/v3/assistant`: manual, inspecciona documents, retrievedContext y enrichedPrompt en AssistantServiceConventionalV3.

POST `/api/v3.1/assistant`: QuestionAnswerAdvisor, inspecciona el advisor en AssistantServiceAdvisorV3.

POST `/api/v3.2/assistant`: tool-based, recorrido descrito abajo. Las tres comparten índice y tienen memorias independientes. El advisor usa topK 3 y umbral 0.45; manual y tool-based conservan el tratamiento especial de códigos. V4/V5 conservan el flujo tool-based. Validación local pendiente.

### Recorrido tool-based

Envía el mismo JSON a `POST /api/v3.2/assistant`. El perfil predeterminado usa Qwen para conversar y `nomic-embed-text` para obtener embeddings locales. Con Ollama en ejecución, usa `ollama pull nomic-embed-text` una vez y comprueba ambos modelos con `ollama list`. Puedes elegir otro modelo local mediante `OLLAMA_EMBEDDING_MODEL`. Los endpoints V1 y V2 siguen disponibles. Su arranque y sus consultas no necesitan cargar los pesos del modelo de embeddings.

**Recorrido en IntelliJ**

1. Pon un breakpoint en `AssistantServiceV3.ask`. Con `DEMO-001` y una conversación nueva pregunta «¿Cuál fue mi última compra rechazada?». V3 añade `searchPolicies` a las herramientas de `TransactionTools`. Sigue el ciclo de tool calling de V2. Pide `NEWEST` y límite 1 para la última operación. Para observar una llamada documental posterior, pregunta primero por la última compra rechazada y luego por el significado del código.
2. En la misma conversación pregunta «¿Qué significa ese código de error?». Pon breakpoints en `TransactionTools.getTransactionById` y `PolicySearchV3.searchPolicies` para observar las herramientas que el modelo elige y el contexto que recupera.
3. En `PolicySearchV3.index`, inspecciona `chunks` antes de `candidate.add`. Cada párrafo temático conserva su título, aviso educativo, archivo y número de párrafo. El índice se publica en RAM al terminar la primera carga. Otra búsqueda reutiliza los vectores y calcula el embedding de su propia consulta. Reiniciar la aplicación permite indexar cambios en los Markdown.
4. En `searchPolicies`, observa la búsqueda por similitud y los párrafos devueltos. Una consulta general recupera hasta tres fragmentos. Para un código se amplía la búsqueda y se exige coincidencia del identificador. El índice contiene únicamente políticas ficticias.
5. Continúa con «¿Qué debo hacer para resolverlo?» y «¿Cuánto tiempo tardaría la aclaración?». Repite el seguimiento en otra conversación para observar el aislamiento. V3 mantiene hasta 20 mensajes en su propia memoria. El advisor guarda los mensajes intercambiados con el modelo antes de validar la salida estructurada, así que un turno inválido también puede quedar en el historial.

Para comparar límites, prueba «¿Mi última transferencia enviada excedió los límites establecidos por el banco?» en ambas cuentas. En DEMO-001, TX008 está pendiente. En DEMO-002, TX023 está completada. Inspecciona las fechas inclusivas, el estado y el tipo en la llamada a `getTransactionSummary`. La política distingue 10000 MXN por envío y 25000 MXN de envíos completados por día.

V3 reutiliza el ciclo de tool calling de V2 y agrega `searchPolicies` como herramienta. El modelo decide cuándo consultar ledger y políticas, incluso en preguntas mixtas. El resultado depende de la selección de herramientas, la recuperación y la interpretación del texto. La demo usa cuentas ficticias seleccionables y carece de autenticación.


## V4 · Evals de V3

Las evals ejecutan el flujo real contra Ollama local y comparan la respuesta con expectativas simples para cada caso. No se ejecutan durante `mvn verify`.

Con Ollama activo y `qwen2.5:7b` y `nomic-embed-text` instalados, ejecuta:

```sh
mvn -Dtest=AssistantV3EvaluationTest -DrunEvals=true test
```

El reporte imprime PASS/FAIL por caso, la expectativa y la respuesta real. Los seis casos comprueban una comisión recuperada por RAG, un código conocido, uno desconocido, una consulta exacta al ledger, la última compra rechazada y una pregunta que combina TX002 con la política E001. Las evals usan tolerancias pequeñas como texto esperado, ID de transacción y `requiresHumanReview`. No intentan juzgar toda la redacción.

En IntelliJ puedes ejecutar `AssistantV3EvaluationTest` agregando `-DrunEvals=true` a la configuración de pruebas. Un resultado FAIL identifica una capacidad que el modelo todavía no resuelve consistentemente. Conserva el nombre y la expectativa del caso al comparar cambios en el prompt o configuración.

## V5 · Observabilidad de IA

V5 mantiene el flujo funcional de V3 con su propia memoria y agrega observabilidad. Spring AI ya crea observaciones para las llamadas de `ChatClient`, advisors, modelos de chat y embeddings, vector store y herramientas. Micrometer registra métricas y OpenTelemetry exporta las trazas por OTLP. Las métricas nativas pueden acumular actividad de otras versiones porque comparten los mismos beans.

La instrumentación propia de V5 es una observación para el tiempo y resultado de la operación completa y un contador con resultados acotados para la salida estructurada. Spring MVC y Actuator registran el tiempo HTTP. El vector store y el modelo de embeddings registran duración; las observaciones de vector store pueden incluir los documentos devueltos en la traza cuando la implementación los publica. V5 no registra IDs de cuenta/conversación como tags de métricas ni habilita contenidos de prompts, respuestas o argumentos de herramientas.

### Métricas

Con la app iniciada, consulta:

- `GET /actuator/metrics` para enumerar métricas.
- `GET /actuator/metrics/http.server.requests` para solicitudes HTTP.
- `GET /actuator/metrics/gen_ai.client.operation` para operaciones de modelo, si Ollama reporta uso al cliente.
- `GET /actuator/metrics/spring.ai.tool` para llamadas a herramientas.
- `GET /actuator/metrics/db.vector.client.operation` para búsquedas del vector store.
- `GET /actuator/metrics/fintech.ai.assistant.request` para el tiempo total del flujo V5.
- `GET /actuator/metrics/fintech.ai.structured.output?tag=result:valid` para respuestas estructuradas válidas.

Los nombres disponibles dependen de las observaciones que el proveedor y la implementación emitan. Tokens se muestran solo si el modelo devuelve datos de uso. No se fabrica un conteo cuando Ollama no lo reporta.

### Jaeger local

Docker no estaba instalado en el entorno durante la implementación, así que Jaeger no se pudo iniciar aquí. Con Docker disponible, ejecuta Jaeger como contenedor independiente:

```sh
docker run --rm --name jaeger \
  -p 16686:16686 \
  -p 4317:4317 \
  -p 4318:4318 \
  cr.jaegertracing.io/jaegertracing/jaeger:2.23.0
```

Después inicia la app y envía una solicitud a `POST /api/v5/assistant`. Abre `http://localhost:16686`, selecciona el servicio y consulta las trazas. Usa los spans para seguir HTTP, ChatClient, advisor de memoria, invocaciones al modelo, tools y consultas del vector store según el camino tomado. Una pregunta por movimiento podría no generar un span RAG; una pregunta por política debe llamar a `searchPolicies`.

El exportador OTLP apunta por defecto a `http://localhost:4318/v1/traces`. Puedes configurar otra dirección con `OTEL_EXPORTER_OTLP_TRACES_ENDPOINT`. El muestreo local está en 100%. Mantén apagados los atributos de contenido de herramientas: los argumentos pueden contener datos privados.

### Perfil opcional de diagnóstico local

Solo con datos ficticios, activa `ollama,observability-dev` en Active profiles de IntelliJ (o VM option `-Dspring.profiles.active=ollama,observability-dev`). Reinicia y repite la consulta con una conversación nueva. En Jaeger abre el span de la herramienta y busca `spring.ai.tool.call.arguments` y `spring.ai.tool.call.result`. Los prompts, completions y resultados RAG se registran en logs correlacionados con la traza; no necesariamente aparecen en Jaeger. Para desactivar, vuelve a `ollama` y reinicia. No elimina trazas o logs anteriores. Nunca habilites este perfil con datos reales ni en producción. El perfil afecta todas las versiones, no solo V5. Validación local pendiente.

### Recorrido didáctico y breakpoints

1. Pon breakpoints en `AssistantControllerV5.ask` y `AssistantServiceV5.ask`. Envía la consulta de HEB. Compara el span HTTP y la observación de la llamada al modelo con las métricas Actuator.
2. Prueba la comisión SPEI. Sigue `PolicySearchV3.searchPolicies` y `SimpleVectorStore.similaritySearch`. Verás el span del vector store y, si la implementación lo expone, documentos recuperados. No se registra el texto de la pregunta por defecto.
3. Prueba una pregunta de seguimiento con la misma cuenta y conversación. El advisor de memoria genera su propia observación. La operación concreta del repositorio RAM no publica cantidad de mensajes, así que V5 no inventa esa métrica.
4. Usa una salida vacía o JSON inválido con el proveedor simulado de las pruebas. Revisa el contador `fintech.ai.structured.output` y el resultado/error de la observación de la solicitud.
5. Las herramientas registran su nombre y duración automáticamente. Para ver argumentos, utiliza breakpoints con los fixtures sintéticos. No actives su exportación a las trazas.

Jaeger usa almacenamiento transitorio en esta configuración local. Los nombres exactos de spans, token usage y documentos recuperados dependen del proveedor y del VectorStore. En Ollama, confirma que las métricas token estén presentes antes de interpretarlas.

## V4.1 · Hybrid Evals

Conserva V4 (reglas y coincidencias literales) y comparte sus seis casos en `EvaluationDataset`, ahora con referencias semánticas. V4.1 evalúa V3.2: IDs exactos, revisión humana y respuesta no vacía, más un juez LLM sin memoria ni tools. Reporta reglas, semántica, resultado híbrido y errores de ejecución por separado. El mismo Qwen local actúa como juez; no es una evaluación independiente ni mide faithfulness/retrieval. Las dos suites generan respuestas independientes, por lo que pueden variar.

```bash
mvn -Dtest=AssistantV3HybridEvaluationTest -DrunEvals=true test
```

En IntelliJ ejecuta esa clase con VM option `-DrunEvals=true`. Breakpoints: `LlmJudge.evaluate` y el cálculo de `rules`. Validación local pendiente.
