# Fintech AI Assistant

[English](README.md) | **Español**

Proyecto educativo de IA aplicada a fintech con Java 21, Spring Boot, Spring AI y Ollama. Asistente de solo lectura para 60 transacciones ficticias en MXN, distribuidas entre DEMO-001 y DEMO-002. No ejecuta operaciones financieras.

## Arquitectura y evolución

| Versión | Capacidad | Entrada |
|---|---|---|
| V1 | Tool Calling y salida estructurada | /api/v1/assistant |
| V2 | Memoria conversacional | /api/v2/assistant |
| V3 | RAG manual | /api/v3/assistant |
| V3.1 | RAG con QuestionAnswerAdvisor | /api/v3.1/assistant |
| V3.2 | RAG dirigido por herramientas | /api/v3.2/assistant |
| V4 | Evaluación determinista | AssistantV3EvaluationTest |
| V4.1 | Evaluación híbrida | AssistantV3HybridEvaluationTest |
| V5 | Observabilidad | /api/v5/assistant |

### V1 y V2: ciclo de herramientas

```mermaid
flowchart LR
 U[Usuario] --> C[REST Controller]
 C --> A[ChatClient]
 A --> L[LLM]
 L -->|Tool call JSON| T[TransactionTools]
 T --> D[Ledger en RAM]
 D --> T
 T -->|Evidencia| L
 L --> B[BeanOutputConverter]
 B --> V[Validación Java]
 V --> U
 M[Chat Memory V2+] <--> A
```

V1 no conserva historial. V2 incorpora MessageChatMemoryAdvisor con memoria por cuenta y conversación. Java selecciona la cuenta antes de exponer las herramientas; valida los campos de salida y que los IDs pertenezcan a la cuenta. Esto no garantiza exactitud semántica.

### V3: indexación documental

```mermaid
flowchart LR
 D[Políticas Markdown] --> C[Fragmentos y metadatos]
 C --> E[EmbeddingModel]
 E --> S[SimpleVectorStore RAM]
 Q[Consulta] --> E2[Embedding de consulta]
 E2 --> S
 S --> R[Pasajes relevantes]
```

### Comparación de las tres variantes RAG

```mermaid
flowchart TD
 Q[Pregunta] --> M[V3: Java recupera contexto]
 Q --> A[V3.1: QuestionAnswerAdvisor recupera contexto]
 Q --> L[V3.2: LLM decide si llama una herramienta]
 M --> S[Vector Store]
 A --> S
 L -->|searchPolicies| S
 L -->|TransactionTools| T[Ledger]
 S --> P[Pasajes de texto]
 P --> F[LLM genera respuesta]
 T --> L
 L --> F
```

V3 y V3.1 recuperan contexto antes de la generación. V3.2 permite recuperar políticas después de consultar una transacción. Los embeddings sirven para buscar; el LLM recibe texto, no los vectores.

## Ejecución local

Requiere Java 21, Maven y Ollama. En IntelliJ abre pom.xml y ejecuta FintechApplication.

```bash
ollama pull qwen2.5:7b
ollama pull nomic-embed-text
mvn spring-boot:run
```

El perfil predeterminado es ollama. Variables opcionales: OLLAMA_BASE_URL, OLLAMA_CHAT_MODEL y OLLAMA_EMBEDDING_MODEL. Para OpenAI activa el perfil openai y configura OPENAI_API_KEY; OPENAI_CHAT_MODEL es opcional (gpt-4o-mini por defecto). El proveedor recibe preguntas y evidencia pertinente.

```bash
curl -X POST http://localhost:8080/api/v5/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"demo-001","question":"¿Cuál fue mi última compra rechazada?"}'
```

Resultado esperado: TX002, Amazon, 980.90 MXN, rechazada. Para HEB, TX001 corresponde a 225 MXN. El ledger se genera al iniciar con fecha de Monterrey y utiliza BigDecimal para importes.

## Detalles y recorrido de V3

POST `/api/v3/assistant`: manual, inspecciona documents, retrievedContext y enrichedPrompt en AssistantServiceConventionalV3.

POST `/api/v3.1/assistant`: QuestionAnswerAdvisor, inspecciona el advisor en AssistantServiceAdvisorV3.

POST `/api/v3.2/assistant`: tool-based, recorrido descrito abajo. Las tres comparten índice y tienen memorias independientes. El advisor usa topK 3 y umbral 0.45; manual y tool-based conservan el tratamiento especial de códigos. V4/V5 conservan el flujo tool-based. 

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

## V4.1 · Hybrid Evals

Conserva V4 (reglas y coincidencias literales) y comparte sus seis casos en `EvaluationDataset`, ahora con referencias semánticas. V4.1 evalúa V3.2: IDs exactos, revisión humana y respuesta no vacía, más un juez LLM sin memoria ni tools. Reporta reglas, semántica, resultado híbrido y errores de ejecución por separado. El mismo Qwen local actúa como juez; no es una evaluación independiente ni mide faithfulness/retrieval. Las dos suites generan respuestas independientes, por lo que pueden variar.

```bash
mvn -Dtest=AssistantV3HybridEvaluationTest -DrunEvals=true test
```

En IntelliJ ejecuta esa clase con VM option `-DrunEvals=true`. Breakpoints: `LlmJudge.evaluate` y el cálculo de `rules`. Las pruebas locales han mostrado tanto 5/6 como ejecuciones exitosas; la causa del fallo intermitente no está identificada.

```mermaid
flowchart LR
 D[EvaluationDataset] --> A[Asistente V3.2]
 A --> R[Respuesta]
 R --> J[Reglas Java]
 R --> L[Juez LLM V4.1]
 D --> L
 J --> H[Resultado híbrido]
 L --> H
```

## V5 · Observabilidad de IA

V5 mantiene el flujo funcional de V3 con su propia memoria y agrega observabilidad. Spring AI ya crea observaciones para las llamadas de `ChatClient`, advisors, modelos de chat y embeddings, vector store y herramientas. Micrometer registra métricas y OpenTelemetry exporta las trazas por OTLP. Las métricas nativas pueden acumular actividad de otras versiones porque comparten los mismos beans.

La instrumentación propia de V5 es una observación para el tiempo y resultado de la operación completa y un contador con resultados acotados para la salida estructurada. Spring MVC y Actuator registran el tiempo HTTP. El vector store y el modelo de embeddings registran duración; las observaciones de vector store pueden incluir los documentos devueltos en la traza cuando la implementación los publica. Por defecto, V5 no registra IDs de cuenta/conversación como tags de métricas ni habilita contenidos de prompts, respuestas o argumentos de herramientas.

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

Jaeger se ha ejecutado localmente con Docker y se han inspeccionado trazas reales. Inicia el contenedor independiente:

```sh
docker run -d --name jaeger \
  -p 127.0.0.1:16686:16686 \
  -p 127.0.0.1:4317:4317 \
  -p 127.0.0.1:4318:4318 \
  cr.jaegertracing.io/jaegertracing/jaeger:2.23.0
```

Después inicia la app y envía una solicitud a `POST /api/v5/assistant`. Abre `http://localhost:16686`, selecciona el servicio y consulta las trazas. Usa los spans para seguir HTTP, ChatClient, advisor de memoria, invocaciones al modelo, tools y consultas del vector store según el camino tomado. Una pregunta por movimiento podría no generar un span RAG; una pregunta por política debe llamar a `searchPolicies`.

El exportador OTLP apunta por defecto a `http://localhost:4318/v1/traces`. Puedes configurar otra dirección con `OTEL_EXPORTER_OTLP_TRACES_ENDPOINT`. El muestreo local está en 100%. Mantén apagados los atributos de contenido de herramientas: los argumentos pueden contener datos privados.

### Perfil opcional de diagnóstico local

Solo con datos ficticios, activa `ollama,observability-dev` en Active profiles de IntelliJ (o VM option `-Dspring.profiles.active=ollama,observability-dev`). Reinicia y repite la consulta con una conversación nueva. En Jaeger abre el span de la herramienta y busca `spring.ai.tool.call.arguments` y `spring.ai.tool.call.result`. Los prompts, completions y resultados RAG se registran en logs correlacionados con la traza; no necesariamente aparecen en Jaeger. Para desactivar, vuelve a `ollama` y reinicia. No elimina trazas o logs anteriores. Nunca habilites este perfil con datos reales ni en producción. El perfil afecta todas las versiones, no solo V5. Activación del perfil y contenido de herramientas comprobados localmente.

### Recorrido didáctico y breakpoints

1. Pon breakpoints en `AssistantControllerV5.ask` y `AssistantServiceV5.ask`. Envía la consulta de HEB. Compara el span HTTP y la observación de la llamada al modelo con las métricas Actuator.
2. Prueba la comisión SPEI. Sigue `PolicySearchV3.searchPolicies` y `SimpleVectorStore.similaritySearch`. Verás el span del vector store y, si la implementación lo expone, documentos recuperados. No se registra el texto de la pregunta por defecto.
3. Prueba una pregunta de seguimiento con la misma cuenta y conversación. El advisor de memoria genera su propia observación. La operación concreta del repositorio RAM no publica cantidad de mensajes, así que V5 no inventa esa métrica.
4. Usa una salida vacía o JSON inválido con el proveedor simulado de las pruebas. Revisa el contador `fintech.ai.structured.output` y el resultado/error de la observación de la solicitud.
5. Las herramientas registran su nombre y duración automáticamente. Para ver argumentos, utiliza breakpoints con los fixtures sintéticos. También puedes usar el perfil de diagnóstico exclusivamente con datos ficticios.

Jaeger usa almacenamiento transitorio en esta configuración local. Los nombres exactos de spans, token usage y documentos recuperados dependen del proveedor y del VectorStore. En Ollama, confirma que las métricas token estén presentes antes de interpretarlas.


```mermaid
flowchart LR
 A[Spring Boot / Spring AI] --> M[Micrometer Observation]
 M --> O[OpenTelemetry]
 O -->|OTLP| J[Jaeger]
 M --> R[MeterRegistry]
 R --> E[Actuator Metrics]
```

## Verificación y limitaciones

Ejecuta `mvn verify` para las pruebas convencionales con proveedor simulado; no requieren pesos del modelo ni credenciales. Las evals reales son opt-in. Se observó un fallo intermitente en la última compra rechazada, seguido de ejecuciones correctas sin modificar la lógica de negocio. No se ha determinado la causa raíz. Una salida válida no garantiza exactitud factual.

La demo no tiene autenticación, usa datos y políticas ficticios, memoria e índice no persistentes, y un juez que comparte modelo con el asistente. No está preparada para producción. Jaeger es independiente del flujo funcional; el escenario de caída del exportador no se ha probado localmente.

