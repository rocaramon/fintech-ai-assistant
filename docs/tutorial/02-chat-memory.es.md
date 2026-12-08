# Unidad 02 · Conversational Memory

*Recordar el contexto de la conversación*

[Inicio](../../README.es.md) | [English](02-chat-memory.md)

## Caso de uso
**Cliente:** «¿De cuánto fueron mis últimas compras en HEB y Costco?»

**Respuesta esperada:** «HEB: $225.00 MXN. Costco: $2,100.50 MXN.»

**Cliente:** «¿Y la anterior en Costco?»

**Respuesta esperada:** «Tu compra anterior fue de $2,122.43 MXN.»

El historial aporta la referencia a la compra anterior. Para aislar el efecto de la memoria, también se prueba una conversación que comienza únicamente con Costco y continúa con «¿Y la anterior?». Sin ese contexto, la segunda pregunta no identifica un comercio.

## Problema y concepto
Una pregunta de seguimiento como «¿Cuánto gasté en esa compra?» necesita el turno anterior. La memoria aporta mensajes recientes como contexto; no es una base de datos de hechos financieros verificados.

![Memoria por cuenta y conversación](../diagrams/v2-chat-memory.svg)

## Implementación
[AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java) construye una clave accountId + ":" + conversationId. [MemoryService.java](../../src/main/java/dev/fintech/assistant/memory/MemoryService.java) usa MessageWindowChatMemory con hasta 20 mensajes y MessageChatMemoryAdvisor. El servicio instruye al modelo para resolver referencias mediante el historial y verificar hechos con herramientas.

```java
MessageWindowChatMemory.builder().maxMessages(20).build();
// Parámetro del advisor de ChatClient:
// .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, memoryId))
```

## Práctica
Reproduce los dos primeros turnos de la ilustración en el endpoint con memoria. No reutilices una conversación de V1: las implementaciones tienen memorias independientes.

```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-demo","question":"¿De cuánto fueron mis últimas compras en HEB y Costco?"}'
```

```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-demo","question":"¿Y la anterior en Costco?"}'
```

Esperado: TX050, $2,122.43 MXN en la segunda respuesta. Inspecciona el historial y la búsqueda de movimientos; el resultado debe basarse en los datos y no solo en la memoria.

### Aislar el efecto de la memoria

```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-a","question":"¿Cuál fue mi última compra en Costco?"}'
```

```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-a","question":"¿Y la anterior?"}'
```

Esperado: TX005 ($2,100.50 MXN) y luego TX050 ($2,122.43 MXN). Repite solo la segunda pregunta con un identificador nuevo:

```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-b","question":"¿Y la anterior?"}'
```

El asistente debería pedir aclaración porque no tiene el comercio en el historial. Repite con DEMO-002 y el conversationId original para explorar el aislamiento por cuenta. Compara también con V1, que no mantiene historial entre peticiones. El comportamiento del modelo puede variar.

## Depuración
Inspecciona AssistantController.memoryId y la configuración del advisor en MemoryService.ask. Compara el historial de dos claves y observa cómo la herramienta vuelve a verificar datos.

## Limitaciones y siguiente paso
La memoria es transitoria y se separa por identificadores proporcionados, no por identidades autenticadas. El advisor puede almacenar la salida antes de su validación. Para añadir políticas bancarias nuevas necesitamos recuperar documentos, como veremos en el capítulo de RAG.

[Spring AI Chat Memory](https://docs.spring.io/spring-ai/reference/1.1/api/chat-memory.html)

---

[← Tool Calling y salida estructurada](01-tool-calling.es.md) | [Índice](../../README.es.md) | [Retrieval-Augmented Generation →](03-rag.es.md)
