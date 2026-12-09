# Fintech AI Assistant

[English](README.md) | **Español**

**Construyendo un asistente bancario conversacional con Java y Spring AI**

![Java 21](https://img.shields.io/badge/Java-21-2563eb) ![Spring Boot 3.5.16](https://img.shields.io/badge/Spring%20Boot-3.5.16-16a34a) ![Spring AI 1.1.8](https://img.shields.io/badge/Spring%20AI-1.1.8-16a34a) ![Ollama](https://img.shields.io/badge/LLM-Ollama-475569) ![Jaeger](https://img.shields.io/badge/Tracing-Jaeger-7c3aed)

Un cliente no necesita conocer identificadores internos ni navegar por menús para preguntar por sus movimientos. Este proyecto construye un asistente bancario que permite consultar compras, aclarar transacciones y conocer las políticas de la institución mediante lenguaje natural.

Es un tutorial práctico de Applied AI Engineering: cada unidad incorpora una capacidad o aborda un problema de calidad. La demo es de solo lectura, usa 60 transacciones sintéticas en MXN de dos cuentas ficticias (DEMO-001 y DEMO-002), y no ejecuta operaciones financieras. La interfaz siguiente es una ilustración del producto. Este repositorio implementa la API REST; el frontend funcional en React y TypeScript está disponible en el proyecto complementario [Fintech AI Assistant UI](https://github.com/rocaramon/fintech-ai-assistant-ui/blob/main/README.es.md).

## Una conversación con el banco

![Conversación bancaria anotada: Tool Calling, memoria y RAG](docs/diagrams/banking-conversation-es.svg)

*Respuestas esperadas ilustrativas, basadas en los datos y políticas ficticios de DEMO-001. No es una captura de una ejecución real. Para reproducir cada capacidad utiliza el endpoint de la unidad correspondiente.*

[01 · Tool Calling](docs/tutorial/01-tool-calling.es.md) · [02 · Conversational Memory](docs/tutorial/02-chat-memory.es.md) · [03 · RAG](docs/tutorial/03-rag.es.md)

## Arquitectura

![Architecture overview](docs/diagrams/architecture-overview.svg)

Java controla la selección de cuenta, búsqueda de transacciones, aritmética y validación de respuestas. Spring AI orquesta el modelo y las herramientas. RAG recupera fragmentos de políticas; la evaluación y la telemetría cumplen propósitos diferentes.

## Ruta de aprendizaje · Follow along

Empieza con el [inicio rápido](#inicio-rápido) y usa la cuenta DEMO-001. Las primeras tres unidades construyen capacidades de atención al cliente; las dos últimas evalúan y diagnostican el sistema. Los números de unidad indican el orden didáctico, no versiones de software.

### Etapa 1 · Construir el asistente

#### Unidad 01 · [Tool Calling & Structured Output](docs/tutorial/01-tool-calling.es.md)
*Conectar el modelo con los datos del cliente.*

**¿De cuánto fueron mis últimas compras en HEB y Costco?** Empieza con una consulta individual y después combina dos comercios. Inspecciona las llamadas a `searchTransactions`, sus argumentos y la respuesta estructurada. Esperado: HEB $225.00 y Costco $2,100.50 MXN.

[`ToolCallingService`](src/main/java/dev/fintech/assistant/toolcalling/ToolCallingService.java) · POST `/api/v1/assistant`

#### Unidad 02 · [Conversational Memory](docs/tutorial/02-chat-memory.es.md)
*Recordar el contexto de la conversación.*

**¿Y la anterior en Costco?** Repite la consulta inicial en el endpoint con memoria y usa el mismo identificador de conversación para la continuación. Esperado: $2,122.43 MXN. Aísla además la prueba con una pregunta que mencione solo Costco y después «¿Y la anterior?», comparando con una conversación nueva. La memoria no sustituye la consulta de movimientos.

[`MemoryService`](src/main/java/dev/fintech/assistant/memory/MemoryService.java) · POST `/api/v2/assistant`

#### Unidad 03 · [Retrieval-Augmented Generation (RAG)](docs/tutorial/03-rag.es.md)
*Incorporar el conocimiento específico del banco.*

**¿Cuánto cuesta enviar un SPEI?** Compara las tres formas de recuperar políticas. Esperado: $5 MXN por envío completado. Después pregunta **¿Cuál fue mi última compra rechazada y cuál fue el motivo?** El RAG mediante herramientas puede recuperar la compra de Amazon ($980.90 MXN, E001) y consultar el catálogo de errores: saldo disponible insuficiente.

| Implementación | POST |
|---|---|
| [Manual RAG](src/main/java/dev/fintech/assistant/rag/ManualRagService.java) | `/api/v3/assistant` |
| [Advisor RAG](src/main/java/dev/fintech/assistant/rag/AdvisorRagService.java) | `/api/v3.1/assistant` |
| [Tool-based RAG](src/main/java/dev/fintech/assistant/rag/ToolBasedRagService.java) | `/api/v3.2/assistant` |

### Etapa 2 · Evaluar y diagnosticar

#### Unidad 04 · [AI Evaluation](docs/tutorial/04-ai-evaluation.es.md)
*Validar la calidad de las respuestas.*

**¿Cómo sabemos que la respuesta es correcta?** Si el asistente identifica la compra rechazada pero afirma que fue de $150 MXN, una regla que solo comprueba ID y revisión puede pasar. Compara la evaluación determinista con la híbrida, que también contrasta el texto con la referencia.

[`DeterministicEvaluationTest`](src/test/java/dev/fintech/assistant/evaluation/deterministic/DeterministicEvaluationTest.java) · [`HybridEvaluationTest`](src/test/java/dev/fintech/assistant/evaluation/hybrid/HybridEvaluationTest.java)

```bash
mvn -Dtest=DeterministicEvaluationTest -DrunEvals=true test
mvn -Dtest=HybridEvaluationTest -DrunEvals=true test
```

V4 y V4.1 son identificadores históricos de las evaluaciones, no endpoints REST.

#### Unidad 05 · [AI Observability](docs/tutorial/05-observability.es.md)
*Comprender y diagnosticar el comportamiento del asistente.*

**¿Por qué no encontró mi última compra rechazada?** Investiga el fallo intermitente observado durante las evaluaciones: compara argumentos reales, resultado de la herramienta y respuesta final en Jaeger. Reproducimos el fallo e identificamos un filtro de comercio incorrecto; la causa raíz original sigue sin confirmarse.

[`ObservabilityService`](src/main/java/dev/fintech/assistant/observability/ObservabilityService.java) · POST `/api/v5/assistant`

## Engineering Labs

[Lab 01 · Docker & Containerization](docs/labs/01-docker.es.md)

Laboratorio opcional de infraestructura, separado de la ruta principal de Applied AI.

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

## Proyectos relacionados

| Proyecto | Responsabilidad |
|---|---|
| [Fintech AI Assistant](https://github.com/rocaramon/fintech-ai-assistant/blob/main/README.es.md) | Backend Java + Spring AI: Tool Calling, memoria, RAG, evaluación y observabilidad. |
| [Fintech AI Assistant UI](https://github.com/rocaramon/fintech-ai-assistant-ui/blob/main/README.es.md) | Frontend React + TypeScript: componentes, estado, integración REST y pruebas. Laboratorio de 60 minutos. |

## Referencias

- [Spring AI 1.1 documentation](https://docs.spring.io/spring-ai/reference/1.1/)
- [Spring Boot 3.5.16](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/)
