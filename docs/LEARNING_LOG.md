# Learning log — Applied AI in fintech

## 2026-12-07 — V1 and V2

This educational project uses synthetic MXN transactions, Java, Spring Boot, Spring AI and local Ollama/Qwen. Status labels distinguish observed behavior, implemented mitigations and validated results.

| Topic | Observation | Lesson / mitigation | Status |
|---|---|---|---|
| Tool calling | The model requested transaction tools through structured arguments. | Spring AI maps arguments to Java types and invokes methods; the ledger remains the source of financial facts. | Observed in debugger |
| Multiple tool calling | A question about HEB and Costco produced two tool calls in one assistant message. | One user request can trigger several tool executions. | Observed in debugger |
| Semantic errors | Qwen selected OLDEST for a latest-purchase query. | Describe sort semantics and test results against known fixtures. | Observed; mitigation pending validation |
| Invalid tool arguments | Qwen sent COMPLETED in Filter.type; Jackson rejected the enum before the tool method ran. | Distinguish type from status in @ToolParam descriptions. Do not silently coerce invalid financial filters. | Descriptions implemented; retest pending |
| Structured output | BeanOutputConverter received empty content for a V1 follow-up. | An output schema does not guarantee valid model output. Preserve format instructions, inspect raw text before conversion, and return a nonfinancial fallback for blank responses. | Mitigation implemented; retest pending |
| Chat memory | V2 answered a follow-up that failed in V1. | MessageChatMemoryAdvisor enriches requests with conversation history; V1 remains stateless. | Observed manually; isolation tests pending |
| Ambiguous intent | V1 lacked the context for a follow-up question. | Ask a clarifying question rather than guessing the intended query. An empty model response is a generation failure, not proof of ambiguous intent. | Prompt updated in both versions; retest pending |

## Current architecture

- V1: POST /api/v1/assistant, no chat history.
- V2: POST /api/v2/assistant, MessageWindowChatMemory (20 messages per conversation), MessageChatMemoryAdvisor, accountId:conversationId key.
- Both share TransactionTools and DemoLedger. Memory is local RAM and is lost when Spring Boot restarts.
- Both request structured JSON with BeanOutputConverter.getFormat(), inspect raw content, then convert and validate the answer. Blank content returns a generic Spanish demo fallback with no transaction IDs and requiresHumanReview=true. Nonblank invalid JSON and invalid citations still fail closed through the existing error handling.
- Account separation is a demo convention, not authentication or authorization. Production needs verified identity, access checks, retention controls and shared storage if scaled horizontally.

## Next validation

1. Compile and run existing tests.
2. Repeat a complete financial question in both versions.
3. Send a context-dependent follow-up to V1 and V2. V1 should request clarification or return the safe fallback; V2 should use the previous context and verify account facts via tools.
4. Repeat the follow-up with a different conversation or account; prior context must not leak.
5. Exercise empty and malformed outputs and invalid enum arguments with deterministic mocked model responses.
6. Proceed to RAG only after the basic behavior is understood.

No automated test run is claimed for the latest changes.

## 2026-12-07 · Seguimiento de V1/V2 e incorporación de V3

| Categoría | Evidencia y alcance |
|---|---|
| Observaciones | El desarrollador reportó que las últimas pruebas manuales de V1 y V2 y el seguimiento en V2 funcionaron. En ensayos anteriores observó argumentos incorrectos, inversión de NEWEST/OLDEST, confusión tipo/estado, respuestas vacías, IDs incorrectos y fallos intermitentes de contexto. |
| Hipótesis | Una respuesta previa errónea podría condicionar turnos posteriores. El comportamiento intermitente por sí solo no demuestra contaminación entre historiales. Un ID existente tampoco demuestra que corresponda al filtro solicitado. |
| Mitigaciones implementadas | V1/V2 describen los enums, validan la salida y contrastan IDs con el ledger seleccionado. V2 usa un historial por cuenta y conversación. V3 usa una ventana propia por conversación y relee las filas para resolver referencias. El advisor agrega los mensajes antes de validar la salida estructurada, así que también puede guardar respuestas vacías o inválidas. |
| Soluciones validadas | En las últimas pruebas manuales reportadas, V2 resolvió el contexto de la conversación ensayada. Las pruebas HTTP con proveedor simulado comprueban la separación V2/V3, cuentas y conversaciones, los turnos inválidos y la invisibilidad de un ID ajeno. |
| Validaciones pendientes | Medir frecuencia de errores por modelo y formulación. Repetir consultas ambiguas, filtros compuestos y conversaciones largas. Las pruebas de aislamiento verifican las entradas del modelo y el alcance de las herramientas, no la exactitud de toda respuesta futura. |

### Experimentos de V3 con Ollama local

- Con recuperación dejada enteramente a elección de Qwen, el modelo reconoció TX002 pero improvisó el significado de E001 y el plazo de aclaración. V3 recupera explícitamente para los temas reconocidos, vuelve a consultar los IDs de la cuenta e incluye los pasajes en el prompt. La generación de políticas usa esquema nativo y contrasta la fuente con los candidatos recuperados.
- En otra ejecución, el modelo eligió TX047 como la compra rechazada más reciente. Para las referencias simples de última operación, V3 aplica los filtros y el orden en Java. En la conversación repetida con DEMO-001 se obtuvo TX002 → E001 → consultar el saldo disponible → hasta 10 días hábiles desde la documentación completa. Las fuentes fueron error-codes.md y dispute-process.md.
- La consulta de comisión SPEI recuperó banking-fees.md. E999 y la tasa de un depósito a plazo quedaron sin respuesta documentada. TX999 devolvió una lista de IDs vacía. La misma referencia conversacional en otra cuenta, conversación o versión pidió aclaración.
- El índice se construye al primer uso y puede reintentarse si falla. Una prueba con embeddings simulados comprueba la reutilización de los vectores y la coincidencia exacta de códigos. La similitud real se ejercitó con nomic-embed-text local. Queda pendiente medir precisión de recuperación sobre un conjunto más amplio de preguntas.
- En una ejecución Qwen omitió la segunda compra en Costco y el retiro de efectivo de noviembre. Para preguntas simples de gasto, SpendingToolV3 expone solo comercio y mes, reutiliza getTransactionSummary y devuelve su resultado directamente. En el JAR final, Costco sumó **4222.93 MXN** (TX005 y TX050) y noviembre **2254.30 MXN** para DEMO-001 en el snapshot del 7 de diciembre de 2026.
- Qwen también añadió consejos ausentes del texto al parafrasear un código. Para la consulta exacta con un único pasaje de códigos, V3 devuelve esa definición literalmente. Se repitieron los cuatro turnos con el JAR y Ollama locales. Las síntesis abiertas siguen requiriendo contraste con los documentos.
- Verificación final con Java 21 y Maven: 15 pruebas aprobadas y JAR ejecutable. La política de límites se probó tanto con TX008 pendiente (700 MXN, 0 MXN de envíos completados ese día) como con TX023 completada (707.31 MXN por operación y en el acumulado de su día).


### Ajuste de la progresión didáctica de V3

La primera implementación de V3 agregó una clasificación manual de preguntas, lecturas directas del ledger y un flujo de memoria propio. Eso se apartó de la progresión de V1 a V2 y ocultó el ciclo de herramientas que este ejercicio busca enseñar. Se retiraron esos atajos. V3 ahora sigue el mismo patrón de V2 con `ChatClient`, `MessageChatMemoryAdvisor`, `BeanOutputConverter` y herramientas del ledger, agregando la búsqueda de políticas como otra herramienta. La memoria se crea de forma independiente para V3. La generación de documentos y la indexación con `SimpleVectorStore` siguen separadas para observar el flujo de RAG.


## V4 · Evaluación repetible del flujo V3

Se agregó `AssistantV3EvaluationTest`, opt-in con `-DrunEvals=true`. Incluye seis casos de RAG, código conocido y desconocido, consulta por ID, última compra rechazada y mezcla de ledger con política. Cada caso compara solo ID, un término factual y `requiresHumanReview`, e imprime la salida del modelo para facilitar el debugger. No forma parte de `mvn verify` regular. El resultado del modelo puede variar y un FAIL es evidencia para investigar, no prueba aislada de una regresión de código.

La primera ejecución manual posterior a la alineación con V2 mostró que la comisión SPEI se respondió correctamente. Qwen no identificó TX002 en una consulta mixta ni en un seguimiento de memoria, y asignó un significado incorrecto a E001 cuando se le proporcionó TX002. Esos fallos motivan los casos de ledger más política de esta eval. La recuperación documental independiente sí funcionó. Pendiente ejecutar el conjunto opt-in y usar su salida como línea base antes de ajustar el prompt.

### Primera línea base de V4

El 7 de diciembre de 2026 se ejecutó `AssistantV3EvaluationTest` con el perfil Ollama, Qwen 2.5 7B y embeddings locales. Pasaron los seis casos: comisión SPEI, E001, E999 no documentado, TX002 por ID, última compra rechazada y pregunta mixta sobre TX002/E001. Una prueba manual poco antes había fallado en la consulta mixta. Esta diferencia confirma que el resultado del modelo puede variar entre ejecuciones. Se deben repetir las evals al ajustar el prompt y conservar las salidas de cada ejecución para comparar.

## 2026-12-07 · V5 observabilidad de IA

| Instrumentación | Procedencia | Alcance |
|---|---|---|
| HTTP, JVM y endpoint de métricas | Spring Boot Actuator + Micrometer | Incluye métricas disponibles a escala de aplicación. |
| ChatClient, advisors, modelo, embeddings, VectorStore y herramientas | Observaciones nativas de Spring AI | Recogen duración y atributos definidos por cada observación. Se exportan como métricas/trazas al conectar Micrometer Tracing. |
| Trace ID y correlación en logs | Spring Boot + Micrometer Tracing | Propagación por contexto. |
| Tiempo/outcome del flujo completo y validación de structured output | Observación y contador añadidos en AssistantServiceV5 | Etiquetas finitas, sin accountId ni conversationId. |
| Argumentos/respuestas de tools y prompts | No habilitados | Evita exponer datos financieros en logs o spans por defecto. |

Actuator expone health y metrics. El exportador OTLP se configura para Jaeger local. Docker no está instalado en este entorno, así que el backend no se ejecutó aquí. El README incluye el comando independiente del contenedor y el flujo Postman → Jaeger.

Pendiente verificar con el Ollama local las métricas token y la estructura exacta de los spans del camino mixto. El proveedor simulado permite verificar el endpoint V5, nombres de tools y métricas de validación, pero no representa la latencia ni la metadata de Ollama/Jaeger.

## V3 variants

V3 manual, V3.1 QuestionAnswerAdvisor, V3.2 tool-based. Shared index, independent memories. Vanilla retrieves before generation; tool-based can retrieve after ledger calls. Local compilation and comparison pending.

## V4 y V4.1 · Aprendizajes de evaluación

El Evaluation Runner recorre el dataset, invoca el asistente V3.2 y registra los resultados. En V4, `matches()` es el evaluador determinista; `.formatted()` solo construye el reporte. El LLM genera la respuesta, pero Java realiza la comparación.

| Caso | ID esperado | Fragmento textual esperado | Evalúa respuesta completa en V4 |
|---|---|---|---|
| Comisión SPEI | No | 5 MXN | No |
| E001 | No | saldo disponible insuficiente | No |
| E999 | No | document | No |
| TX002 | TX002 | Ninguno | No |
| Última compra rechazada | TX002 | Ninguno | No |
| TX002/E001 | TX002 | saldo disponible insuficiente | No |

Los seis casos comprueban requiresHumanReview. Cuatro comprueban un fragmento textual, dos no comprueban el texto y ninguno evalúa semánticamente la respuesta completa. Un ID esperado nulo tampoco exige una lista vacía en V4.

Ejemplos de falsos positivos: «La comisión no es de 5 MXN sino de 200 MXN» contiene el término esperado; una respuesta que afirma Walmart por 150 MXN puede aprobar el caso TX002 si conserva el ID correcto y el booleano. Una paráfrasis correcta también puede fallar por no contener el término literal.

V4.1 conserva el dataset compartido en EvaluationDataset y agrega reference (Ground Truth definida manualmente). LlmJudge compara pregunta, referencia y respuesta generada, devolviendo correct y reason. Las reglas Java validan IDs exactos y revisión humana; ambas evaluaciones deben aprobar. Se distinguen errores del asistente y del juez. El mismo Qwen local actúa como juez en una llamada separada, sin memoria ni herramientas. No se mide todavía faithfulness ni retrieval relevance; no se planea V4.2 por ahora.

Segunda ejecución local de V4 reportada el 7 de diciembre: 5/6. Falló la última compra rechazada: IDs vacíos y respuesta «No se encontraron compras rechazadas recientes». La causa concreta (selección de herramienta, filtros u otra) no se ha verificado. V4.1 está publicada, pendiente de ejecución local.
