# Fintech AI Assistant

[English](README.md) | **Español**

**Tutorial práctico de Applied AI Engineering con Java y Spring AI**

![Java 21](https://img.shields.io/badge/Java-21-2563eb) ![Spring Boot 3.5.16](https://img.shields.io/badge/Spring%20Boot-3.5.16-16a34a) ![Spring AI 1.1.8](https://img.shields.io/badge/Spring%20AI-1.1.8-16a34a) ![Ollama](https://img.shields.io/badge/LLM-Ollama-475569) ![Jaeger](https://img.shields.io/badge/Tracing-Jaeger-7c3aed)

Aprende a conectar un LLM con lógica de negocio Java, añadir memoria conversacional, comparar tres enfoques de RAG, evaluar respuestas e investigar fallos con trazas. Cada capítulo desarrolla un concepto y conserva su implementación para que puedas compararla con las demás.

La demo es un asistente financiero de solo lectura sobre 60 transacciones sintéticas en MXN de dos cuentas ficticias (DEMO-001 y DEMO-002). No ejecuta operaciones financieras. Está dirigido a desarrolladores con experiencia en Java y Spring Boot, no a banca productiva.

## Arquitectura

![Architecture overview](docs/diagrams/architecture-overview.svg)

Java controla la selección de cuenta, búsqueda de transacciones, aritmética y validación de respuestas. Spring AI orquesta el modelo y las herramientas. RAG recupera fragmentos de políticas; la evaluación y la telemetría cumplen propósitos diferentes.

## Ruta de aprendizaje

Empieza con el [inicio rápido](#inicio-rápido) y usa la cuenta de demostración `DEMO-001`. Los cinco capítulos siguen una consulta de soporte de principio a fin.

### 1. [Tool calling y salida estructurada](docs/tutorial/01-tool-calling.es.md)

**¿Qué pasó con TX002?**

Pregunta por la transacción e inspecciona la llamada a la herramienta Java. Compara el resultado con el JSON final. El registro identifica una compra rechazada en Amazon por 980.90 MXN. Comprueba qué datos aporta la herramienta y qué campos de la respuesta valida el servicio.

| Java | POST |
|---|---|
| [`ToolCallingService`](src/main/java/dev/fintech/assistant/toolcalling/ToolCallingService.java) | `/api/v1/assistant` |

> Prueba ahora con «¿Y de cuánto fue?». La herramienta puede consultar un importe si sabe qué transacción buscar. El capítulo 2 añade la memoria que permite relacionar esa pregunta con TX002.

### 2. [Memoria conversacional](docs/tutorial/02-chat-memory.es.md)

**¿Puede el asistente entender «esa compra»?**

En el endpoint con memoria, pregunta primero por TX002 y luego «¿En qué comercio fue esa compra?». Repite solo la segunda pregunta con otro `conversationId`. Inspecciona los mensajes enviados al modelo en cada caso e identifica qué turno le permite resolver la referencia.

| Java | POST |
|---|---|
| [`MemoryService`](src/main/java/dev/fintech/assistant/memory/MemoryService.java) | `/api/v2/assistant` |

> Ya sabes a qué compra se refiere el usuario y puedes leer `E001` en el registro. ¿De dónde sale la explicación de ese código? En el capítulo 3 consultarás la política del banco que lo define.

### 3. [Recuperación de políticas con RAG](docs/tutorial/03-rag.es.md)

**¿Qué significa el código E001 de TX002?**

Haz la misma pregunta a las tres implementaciones. Sigue el fragmento de política desde el índice hasta el modelo. En RAG manual, localiza dónde Java lo incorpora al prompt. En RAG con advisor, sigue la búsqueda de `QuestionAnswerAdvisor`. En RAG mediante herramientas, observa si el modelo pide `searchPolicies`. Al terminar, identifica qué evidencia respalda el rechazo de la compra y cuál explica el código.

| Java | POST |
|---|---|
| [`ManualRagService`](src/main/java/dev/fintech/assistant/rag/ManualRagService.java) | `/api/v3/assistant` |
| [`AdvisorRagService`](src/main/java/dev/fintech/assistant/rag/AdvisorRagService.java) | `/api/v3.1/assistant` |
| [`ToolBasedRagService`](src/main/java/dev/fintech/assistant/rag/ToolBasedRagService.java) | `/api/v3.2/assistant` |

> Incluso con la política correcta a la vista, el modelo puede citar TX002 y equivocarse en el importe. En el capítulo 4 compararás la respuesta con una referencia y verás qué errores detecta cada evaluación.

### 4. [Evaluación de respuestas](docs/tutorial/04-ai-evaluation.es.md)

**¿Detectarías una respuesta con el importe equivocado?**

Abre el caso «última compra rechazada» en `EvaluationDataset`. Imagina que la respuesta cita TX002 y conserva el indicador de revisión esperado, pero dice «150 MXN». Lee las reglas y predice el veredicto antes de ejecutar las suites. La prueba determinista de ese caso comprueba el ID y el indicador de revisión. El juez híbrido también recibe la referencia con el importe correcto. Cada suite genera su propia respuesta.

Las seis rutas REST conservan sus identificadores de versión. V4 y V4.1 designan las etapas históricas de evaluación del capítulo 4. Ambas se ejecutan con Maven.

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

> Si la evaluación esperaba TX002 y el asistente devolvió una lista vacía, ¿pidió un filtro incorrecto o interpretó mal el resultado? En el capítulo 5 seguirás una petición en Jaeger para distinguir esas dos posibilidades.

### 5. [Observabilidad de IA](docs/tutorial/05-observability.es.md)

**¿Dónde se perdió la evidencia?**

Repite «¿Cuál fue mi última compra rechazada?» en el endpoint instrumentado. Con los datos sintéticos y el perfil de desarrollo del tutorial, abre la traza en Jaeger. Comprueba si el modelo pidió compras con estado `DECLINED`, orden `NEWEST` y límite 1. Sigue el resultado hasta la respuesta final. Si el importe o el ID difieren, señala el primer paso donde puedas observar la discrepancia.

| Java | POST |
|---|---|
| [`ObservabilityService`](src/main/java/dev/fintech/assistant/observability/ObservabilityService.java) | `/api/v5/assistant` |

## Organización del repositorio

```text
fintech-ai-assistant/
├── README.md / README.es.md
├── pom.xml
├── docs/
│   ├── tutorial/      # Cinco capítulos bilingües
│   ├── diagrams/      # Diagramas SVG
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

Las implementaciones de IA se mantienen separadas para facilitar su comparación. Los componentes compartidos incluyen [`DemoLedger`](src/main/java/dev/fintech/assistant/shared/ledger/DemoLedger.java), [`TransactionTools`](src/main/java/dev/fintech/assistant/shared/ledger/TransactionTools.java) y [`PolicySearch`](src/main/java/dev/fintech/assistant/shared/knowledge/PolicySearch.java). Las dos suites de evaluación reutilizan [`EvaluationDataset`](src/test/java/dev/fintech/assistant/evaluation/EvaluationDataset.java) y prueban la implementación RAG basada en herramientas. El juez semántico se encuentra en [`LlmJudge`](src/test/java/dev/fintech/assistant/evaluation/hybrid/LlmJudge.java).

## Inicio rápido

Instala Java 21, Maven, Git y Ollama. Inicia Ollama si no está ejecutándose. Docker solo es necesario para el ejercicio de Jaeger.

```bash
git clone https://github.com/rocaramon/fintech-ai-assistant.git
cd fintech-ai-assistant
ollama pull qwen2.5:7b
ollama pull nomic-embed-text
mvn spring-boot:run
```

Alternativamente, abre pom.xml en IntelliJ IDEA y ejecuta [FintechApplication](src/main/java/dev/fintech/assistant/FintechApplication.java).

```bash
curl -sS -X POST http://localhost:8080/api/v1/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"tutorial-01","question":"¿Cuál fue mi última compra completada en HEB?"}'
```

Ejemplo de respuesta esperada (el texto puede variar):

```json
{
  "answer": "Tu última compra completada en HEB fue de 225 MXN.",
  "transactionIds": [
    "TX001"
  ],
  "requiresHumanReview": false
}
```

El perfil predeterminado es ollama. Configura OLLAMA_BASE_URL, OLLAMA_CHAT_MODEL u OLLAMA_EMBEDDING_MODEL para cambiar los valores locales. Las descargas automáticas están desactivadas. Para OpenAI usa el perfil openai con OPENAI_API_KEY; OPENAI_CHAT_MODEL utiliza gpt-4o-mini por defecto. Las preguntas y evidencias relevantes se envían al proveedor seleccionado. No subas credenciales.

## Compara tres implementaciones RAG

![RAG comparison](docs/diagrams/v3-rag-comparison.svg)

Consulta el [capítulo RAG](docs/tutorial/03-rag.es.md) para estudiar el índice compartido, las diferencias de recuperación y los ejercicios reproducibles.

## Evaluación y diagnóstico

```bash
mvn verify
mvn -Dtest=DeterministicEvaluationTest -DrunEvals=true test
mvn -Dtest=HybridEvaluationTest -DrunEvals=true test
```

El primer comando ejecuta pruebas convencionales con un proveedor simulado; los otros dos requieren Ollama y los modelos descargados. Cada suite genera sus propias respuestas. Una ejecución registrada obtuvo 5 de 6 casos aprobados en ambas suites, con un fallo intermitente en la última compra rechazada. Ejecuciones posteriores pasaron; no se confirmó la causa raíz original. Los capítulos de evaluación y observabilidad explican el caso y cómo investigarlo.

## Alcance y limitaciones

Políticas y transacciones sintéticas, sin autenticación, memoria e índice vectorial transitorios, y juez que utiliza el mismo modelo local. Validación estructural no garantiza exactitud factual. El proyecto demuestra conceptos, no seguridad de producción ni cumplimiento bancario.

[Registro de aprendizaje](docs/LEARNING_LOG.md) · [Código fuente](src/main/java/dev/fintech/assistant/) · [Pruebas](src/test/java/dev/fintech/assistant/)

## Referencias

- [Spring AI 1.1 documentation](https://docs.spring.io/spring-ai/reference/1.1/)
- [Spring Boot 3.5.16](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/)
