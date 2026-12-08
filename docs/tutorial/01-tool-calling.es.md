# Unidad 01 · Tool Calling & Structured Output

*Conectar el modelo con los datos del cliente*

[Inicio](../../README.es.md) | [English](01-tool-calling.md)

## Caso de uso
**Cliente:** «¿Cuál fue mi última compra en Costco?»

**Respuesta esperada:** «Tu última compra en Costco fue de $2,100.50 MXN.»

El cliente no conoce el identificador TX005. El modelo debe traducir su petición a una búsqueda de movimientos de la cuenta DEMO-001. Si pregunta por HEB y Costco juntos, puede solicitar más de una búsqueda y combinar sus resultados. Los importes de los ejemplos provienen del ledger sintético; no son ejecuciones garantizadas.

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

### Consulta doble: Multiple Tool Calling

```bash
curl -sS -X POST http://localhost:8080/api/v1/assistant \
  -H 'Content-Type: application/json' \
  -d '{"accountId":"DEMO-001","conversationId":"tutorial-01-multi","question":"¿De cuánto fueron mis últimas compras en HEB y Costco?"}'
```

Esperado: TX001 (HEB, $225.00 MXN) y TX005 (Costco, $2,100.50 MXN). Inspecciona si el modelo solicita dos llamadas a searchTransactions con merchant HEB y Costco, type PURCHASE, status COMPLETED, sort NEWEST y limit 1. El modelo puede elegir otra secuencia válida; no se garantiza la cantidad de llamadas. Comprueba ambos importes e IDs. Prueba también «¿Cuánto gasté este mes?» y revisa los filtros de fechas y settledExpenses en getTransactionSummary.

### Consulta natural y aislamiento de cuentas
Prueba «¿Qué pasó con mi compra de Amazon de 980.90 pesos?»; el registro TX002 está rechazado. No hace falta que el cliente conozca el ID. Como prueba técnica adicional, «Muéstrame TX002» conserva la utilidad para validar acceso por cuenta.

Prueba «Muéstrame TX002» (Amazon, 980.90 MXN, rechazada, E001) y luego el mismo ID desde DEMO-002. Esa cuenta no debe exponer TX002. El ledger usa fechas de Monterrey y cubre el mes actual y los dos anteriores.

## Depuración
Coloca breakpoints en ToolCallingService.ask y TransactionTools.searchTransactions. Inspecciona filter, sort, limit, las filas devueltas y la salida del modelo. Para estudiar el framework, entra al gestor de Tool Calling y al callback del método.

## Limitaciones y siguiente paso
No hay memoria entre solicitudes HTTP. Seleccionar una cuenta no es autenticarla; un ID válido no demuestra la exactitud del texto. El siguiente capítulo añade memoria sin sustituir la lógica de negocio.

[Spring AI Tool Calling](https://docs.spring.io/spring-ai/reference/1.1/api/tools.html)

---

[Índice](../../README.es.md) | [Memoria conversacional →](02-chat-memory.es.md)
