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

Cinco capítulos, seis implementaciones accesibles por REST y dos suites de evaluación. Los números de capítulo indican el orden del aprendizaje; los identificadores de versión en los endpoints se mantienen para comparar implementaciones. V4 y V4.1 son nombres históricos de las evaluaciones, no versiones de la API.

| Capítulo y concepto | Implementación Java | Endpoint POST o comando Maven | Qué aprenderás |
|---|---|---|---|
| [01 · Tool Calling y salida estructurada](docs/tutorial/01-tool-calling.es.md) | [`ToolCallingService`](src/main/java/dev/fintech/assistant/toolcalling/ToolCallingService.java) | `/api/v1/assistant` | Conectar un LLM con herramientas Java y validar la salida estructurada. |
| [02 · Memoria conversacional](docs/tutorial/02-chat-memory.es.md) | [`MemoryService`](src/main/java/dev/fintech/assistant/memory/MemoryService.java) | `/api/v2/assistant` | Mantener el contexto conversacional aislado. |
| [03 · RAG: recuperación manual](docs/tutorial/03-rag.es.md) | [`ManualRagService`](src/main/java/dev/fintech/assistant/rag/ManualRagService.java) | `/api/v3/assistant` | Recuperar políticas explícitamente antes de llamar al LLM. |
| [03 · RAG: Advisor](docs/tutorial/03-rag.es.md) | [`AdvisorRagService`](src/main/java/dev/fintech/assistant/rag/AdvisorRagService.java) | `/api/v3.1/assistant` | Delegar la recuperación y ampliación del contexto a un Advisor de Spring AI. |
| [03 · RAG: recuperación mediante herramientas](docs/tutorial/03-rag.es.md) | [`ToolBasedRagService`](src/main/java/dev/fintech/assistant/rag/ToolBasedRagService.java) | `/api/v3.2/assistant` | Permitir que el LLM solicite la recuperación de políticas mediante una herramienta. |
| [04 · Evaluación determinista](docs/tutorial/04-ai-evaluation.es.md) | [`DeterministicEvaluationTest`](src/test/java/dev/fintech/assistant/evaluation/deterministic/DeterministicEvaluationTest.java) | `mvn -Dtest=DeterministicEvaluationTest -DrunEvals=true test` | Comprobar respuestas esperadas, evidencias e indicadores de revisión mediante reglas. |
| [04 · Evaluación híbrida / LLM-as-a-Judge](docs/tutorial/04-ai-evaluation.es.md) | [`HybridEvaluationTest`](src/test/java/dev/fintech/assistant/evaluation/hybrid/HybridEvaluationTest.java) | `mvn -Dtest=HybridEvaluationTest -DrunEvals=true test` | Combinar reglas deterministas con juicio semántico. |
| [05 · Observabilidad de IA](docs/tutorial/05-observability.es.md) | [`ObservabilityService`](src/main/java/dev/fintech/assistant/observability/ObservabilityService.java) | `/api/v5/assistant` | Inspeccionar métricas, trazas e interacciones del modelo y las herramientas. |

Cada capítulo incluye el problema, conceptos, diagramas, enlaces al código, ejercicios ejecutables, depuración y limitaciones.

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
