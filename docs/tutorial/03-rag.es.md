# Unidad 03 · Retrieval-Augmented Generation (RAG)

*Incorporar el conocimiento específico del banco*

[Inicio](../../README.es.md) | [English](03-rag.md)

## Caso de uso
**Cliente:** «¿Cuánto cuesta enviar un SPEI?»

**Respuesta esperada:** «La comisión es de $5 MXN por envío completado. Recibir transferencias es gratuito.»

La tarifa pertenece a las políticas ficticias del banco, no al conocimiento general del modelo. Una consulta combinada, «¿Cuál fue mi última compra rechazada y cuál fue el motivo?», necesita además evidencia del ledger y del catálogo de errores.

## Problema y conceptos
Las transacciones son registros estructurados, pero comisiones, códigos de error y políticas son documentos. RAG recupera texto relevante y lo incorpora como evidencia sin reentrenar el modelo. Los embeddings representan texto numéricamente para buscar similitud. El LLM recibe texto recuperado, no vectores.

## Indexación compartida
![Indexación y recuperación documental](../diagrams/v3-rag-indexing.svg)
[PolicySearch.java](../../src/main/java/dev/fintech/assistant/shared/knowledge/PolicySearch.java) lee bajo demanda las [políticas Markdown](../../src/main/resources/knowledge), divide párrafos en chunks con metadatos de origen y los indexa en RAM con SimpleVectorStore y EmbeddingModel (nomic-embed-text por defecto). Reinicia para indexar cambios.

## Tres implementaciones
![RAG manual, advisor y tool-based](../diagrams/v3-rag-comparison.svg)
| Enfoque | Quién controla la recuperación | Momento | Compromiso |
|---|---|---|---|
| Manual | Servicio Java | Antes de generar | Control explícito; más código |
| Advisor | QuestionAnswerAdvisor | Antes de generar | Menos código; menos control directo en esta implementación |
| Mediante herramientas | LLM solicita la herramienta; Java ejecuta | Bajo demanda en el ciclo de herramientas | Flexibilidad; el modelo puede omitir o usar mal la recuperación |

Las tres tienen herramientas transaccionales y memorias independientes. El RAG manual y el RAG mediante herramientas añaden coincidencia exacta de códigos; el RAG con advisor usa directamente topK 3 y umbral 0.45. Para otras consultas, la recuperación manual y por herramienta utiliza los mismos valores; para códigos usa topK 10, umbral 0 y filtro exacto. Es una comparación de orquestación, no un benchmark controlado de calidad de recuperación.

### RAG manual
[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) y [ManualRagService.java](../../src/main/java/dev/fintech/assistant/rag/ManualRagService.java). Java llama policies.retrieve(question), construye retrievedContext y enriquece el prompt antes de generar. Es recuperación explícita, no clasificación de intención con palabras clave.

### RAG con advisor
[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) y [AdvisorRagService.java](../../src/main/java/dev/fintech/assistant/rag/AdvisorRagService.java). Spring AI encapsula recuperación y enriquecimiento:
```java
QuestionAnswerAdvisor.builder(policies.index())
    .searchRequest(SearchRequest.builder()
        .topK(3).similarityThreshold(0.45).build())
    .build();
```
### RAG mediante herramienta
[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) y [ToolBasedRagService.java](../../src/main/java/dev/fintech/assistant/rag/ToolBasedRagService.java). Registra herramientas transaccionales y de políticas:
```java
.tools(tools, policies)
```
El modelo puede solicitar searchPolicies, recibir fragmentos y usarlos en otra llamada. Para una pregunta mixta puede inspeccionar primero la transacción y luego buscar el código de error exacto.

## Práctica
Pregunta lo mismo en los tres endpoints, con conversaciones independientes:
```bash
curl -sS -X POST http://localhost:8080/api/v3/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"rag-v3","question":"¿Cuánto cobra el banco por enviar una transferencia SPEI?"}'
```

```bash
curl -sS -X POST http://localhost:8080/api/v3.1/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"rag-v3.1","question":"¿Cuánto cobra el banco por enviar una transferencia SPEI?"}'
```

```bash
curl -sS -X POST http://localhost:8080/api/v3.2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"rag-v3.2","question":"¿Cuánto cobra el banco por enviar una transferencia SPEI?"}'
```
Esperado: enviar SPEI completado cuesta 5 MXN; recibir es gratuito. Compara pasajes recuperados y respuesta, no solo la redacción.

```bash
curl -sS -X POST http://localhost:8080/api/v3.2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"rag-mixed","question":"¿Cuál fue mi última compra rechazada y cuál fue el motivo?"}'
```
Esperado: TX002, Amazon, $980.90 MXN, E001 y saldo disponible insuficiente. Observa si el modelo consulta primero searchTransactions y después searchPolicies con el código recuperado; no presupongas una secuencia fija. Para una consulta documental independiente, prueba «¿Qué significa el error E005 que apareció al pagar?» y compara con el [catálogo de errores](../../src/main/resources/knowledge/error-codes.md). También puedes consultar E001 directamente como diagnóstico técnico. Prueba E999: no está documentado y debería requerir revisión humana. Prueba un límite diario SPEI: la política ficticia distingue 10,000 MXN por transferencia y 25,000 MXN diarios de envíos completados.

## Depuración
En RAG manual inspecciona retrievedContext y enrichedPrompt; en advisor entra a QuestionAnswerAdvisor; en tool-based usa breakpoints en PolicySearch.searchPolicies y retrieve. Inspecciona consulta, similitud, filtro de códigos y argumentos reales. Usa index para ver inicialización bajo demanda.

## Limitaciones y siguiente paso
El índice es transitorio, los chunks son simples y no medimos recuperación de manera independiente. RAG no garantiza fidelidad a la evidencia. Necesitamos evaluar la calidad de respuesta.

[Spring AI RAG](https://docs.spring.io/spring-ai/reference/1.1/api/retrieval-augmented-generation.html)

---

[← Memoria conversacional](02-chat-memory.es.md) | [Índice](../../README.es.md) | [Evaluación de IA →](04-ai-evaluation.es.md)
