# 2. Memoria conversacional (V2)

[Inicio](../../README.es.md) | [English](02-chat-memory.md)

## Problema y concepto
Una pregunta de seguimiento como «¿Cuánto gasté en esa compra?» necesita el turno anterior. La memoria aporta mensajes recientes como contexto; no es una base de datos de hechos financieros verificados.

![Memoria por cuenta y conversación](../diagrams/v2-chat-memory.svg)

## Implementación
[AssistantControllerV2.java](../../src/main/java/dev/fintech/assistant/AssistantControllerV2.java) construye una clave accountId + ":" + conversationId. [AssistantServiceV2.java](../../src/main/java/dev/fintech/assistant/AssistantServiceV2.java) usa MessageWindowChatMemory con hasta 20 mensajes y MessageChatMemoryAdvisor. El servicio instruye al modelo para resolver referencias mediante el historial y verificar hechos con herramientas.

```java
MessageWindowChatMemory.builder().maxMessages(20).build();
// Parámetro del advisor de ChatClient:
// .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, memoryId))
```

## Práctica
Envía estas peticiones consecutivas con la misma cuenta y conversación:
```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-a","question":"¿Cuál fue mi última compra completada en HEB?"}'
```
```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-a","question":"¿Cuánto gasté en esa compra?"}'
```
Esperado: 225 MXN, TX001. Después utiliza una conversación nueva:
```bash
curl -sS -X POST http://localhost:8080/api/v2/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"memory-b","question":"¿Cuánto gasté en esa compra?"}'
```
El asistente debería pedir aclaración en vez de asumir el contexto anterior. Repite con DEMO-002 y el conversationId original para explorar el aislamiento por cuenta. El comportamiento del modelo puede variar.

## Depuración
Inspecciona memoryId en AssistantControllerV2 y la configuración del advisor en AssistantServiceV2.ask. Compara el historial de dos claves y observa cómo la herramienta vuelve a verificar datos.

## Limitaciones y siguiente paso
La memoria es transitoria y se separa por identificadores proporcionados, no por identidades autenticadas. El advisor puede almacenar la salida antes de su validación. Para añadir políticas bancarias nuevas necesitamos recuperar documentos: V3.

[Spring AI Chat Memory](https://docs.spring.io/spring-ai/reference/1.1/api/chat-memory.html)

---

[← Tool Calling y salida estructurada](01-tool-calling.es.md) | [Índice](../../README.es.md) | [Retrieval-Augmented Generation →](03-rag.es.md)
