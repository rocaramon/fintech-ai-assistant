# 1. Tool Calling y salida estructurada

[Inicio](../../README.es.md) | [English](01-tool-calling.md)

## Problema
Un LLM no conoce las transacciones de un cliente. Necesitamos consultar datos confiables mediante una interfaz de solo lectura, sin inventar importes ni identificadores.

## Concepto
Tool Calling permite al modelo solicitar una operación por nombre y argumentos JSON. Spring AI ejecuta el método Java y devuelve el resultado al modelo. El modelo no ejecuta Java ni consulta directamente el ledger. La salida estructurada define el formato; Java valida después de convertir.

![Flujo de herramientas y respuesta estructurada](../diagrams/v1-tool-calling.svg)

## Implementación
- [AssistantController.java](../../src/main/java/dev/fintech/assistant/api/AssistantController.java): POST /api/v1/assistant, valida la petición y selecciona la cuenta.
- [ToolCallingService.java](../../src/main/java/dev/fintech/assistant/toolcalling/ToolCallingService.java): construye el prompt, registra las herramientas, convierte y valida la respuesta.
- [TransactionTools.java](../../src/main/java/dev/fintech/assistant/shared/ledger/TransactionTools.java): searchTransactions, getTransactionById, getTransactionSummary.
- [DemoLedger.java](../../src/main/java/dev/fintech/assistant/shared/ledger/DemoLedger.java) y [Transaction.java](../../src/main/java/dev/fintech/assistant/shared/ledger/Transaction.java): datos sintéticos y modelo de dominio.

Patrón central de ChatClient (simplificado, no sustituye al servicio):
```java
String raw = client.prompt()
    .system(instructions)
    .user(question)
    .tools(tools)
    .call()
    .content();
```

El servicio real añade al prompt el formato de BeanOutputConverter, convierte JSON a Answer y comprueba campos obligatorios y pertenencia de los IDs a la cuenta. TransactionTools usa BigDecimal para aritmética. Para gasto liquidado utiliza settledExpenses, sin sumar compras rechazadas o pendientes.

## Práctica
```bash
curl -sS -X POST http://localhost:8080/api/v1/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"tutorial-01","question":"¿Cuál fue mi última compra completada en HEB?"}'
```
Ejemplo esperado:
```json
{
  "answer": "Tu última compra completada en HEB fue de 225 MXN.",
  "transactionIds": [
    "TX001"
  ],
  "requiresHumanReview": false
}
```

Prueba «Muéstrame TX002» (Amazon, 980.90 MXN, rechazada, E001) y luego el mismo ID desde DEMO-002. Esa cuenta no debe exponer TX002. El ledger usa fechas de Monterrey y cubre el mes actual y los dos anteriores.

## Depuración
Coloca breakpoints en ToolCallingService.ask y TransactionTools.searchTransactions. Inspecciona filter, sort, limit, las filas devueltas y la salida del modelo. Para estudiar el framework, entra al gestor de Tool Calling y al callback del método.

## Limitaciones y siguiente paso
No hay memoria entre solicitudes HTTP. Seleccionar una cuenta no es autenticarla; un ID válido no demuestra la exactitud del texto. El siguiente capítulo añade memoria sin sustituir la lógica de negocio.

[Spring AI Tool Calling](https://docs.spring.io/spring-ai/reference/1.1/api/tools.html)

---

[Índice](../../README.es.md) | [Memoria conversacional →](02-chat-memory.es.md)
