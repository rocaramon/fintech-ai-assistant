# 4. Evaluación de IA (V4 / V4.1)

[Inicio](../../README.es.md) | [English](04-ai-evaluation.md)

## Problema y conceptos
Un JSON bien formado puede ser incorrecto. La evaluación compara respuestas con el comportamiento esperado. Ground truth es la referencia; las reglas deterministas validan campos y el juez semántico compara significados.

## Dataset compartido
[EvaluationDataset.java](../../src/test/java/dev/fintech/assistant/EvaluationDataset.java) contiene seis casos para V3.2:
| Caso | Evidencia esperada |
|---|---|
| Comisión SPEI | 5 MXN |
| E001 | Saldo disponible insuficiente |
| E999 | No documentado; requiere revisión |
| Transacción exacta | TX002 |
| Última compra rechazada | TX002 |
| Transacción y política | TX002 y saldo insuficiente |

## V4: reglas deterministas
![Evaluación determinista](../diagrams/v4-deterministic-evals.svg)
[AssistantV3EvaluationTest.java](../../src/test/java/dev/fintech/assistant/AssistantV3EvaluationTest.java) comprueba ID esperado si se especifica, fragmento normalizado de texto si se especifica y bandera de revisión. Un ID no demuestra comercio, monto o estado correctos; buscar texto puede ignorar negaciones o rechazar paráfrasis.

```bash
mvn -Dtest=AssistantV3EvaluationTest -DrunEvals=true test
```

## V4.1: evaluación híbrida
![Reglas deterministas y juez semántico](../diagrams/v4.1-hybrid-evals.svg)
[AssistantV3HybridEvaluationTest.java](../../src/test/java/dev/fintech/assistant/AssistantV3HybridEvaluationTest.java) exige lista exacta de IDs, bandera de revisión y respuesta no vacía. [LlmJudge.java](../../src/test/java/dev/fintech/assistant/LlmJudge.java) recibe pregunta, referencia y texto candidato; devuelve veredicto booleano estructurado y motivo. Ambos deben aprobar. El juez no tiene herramientas ni memoria y usa el mismo modelo local que el asistente.

```java
boolean pass = rules && verdict.correct();
```
```bash
mvn -Dtest=AssistantV3HybridEvaluationTest -DrunEvals=true test
```

| | V4 | V4.1 |
|---|---|---|
| Texto | Fragmentos seleccionados | Comparación semántica |
| IDs | Contiene el ID si se especifica | Lista exacta |
| Bandera de revisión | Sí | Sí |
| Llamada extra al modelo | No | Sí |
| Limitación principal | Validación superficial de texto | El juez también puede equivocarse |

## Depuración y resultados observados
En IntelliJ ejecuta cualquiera de las clases con la opción VM -DrunEvals=true. Coloca breakpoints en matches/cálculo de reglas y LlmJudge.evaluate. Inspecciona campos esperados y reales, referencia, candidato y motivo.

En una ejecución local registrada, ambas suites aprobaron 5/6 casos. Fallaron en «¿Cuál fue mi última compra rechazada?» con lista vacía y «No se encontraron compras rechazadas recientes». Esperado: TX002, Amazon, 980.90 MXN. Ejecuciones posteriores pasaron sin cambios de lógica de negocio; no se estableció la causa raíz original.

## Limitaciones y siguiente paso
Cada suite genera respuestas independientes: no es comparación pareada de una misma salida. Seis casos son un dataset didáctico, no un benchmark estadístico. El juez no es independiente y no evalúa por separado recuperación ni fidelidad. Las pruebas convencionales corren con mvn verify y proveedor simulado; las evaluaciones reales son opcionales. En V5 inspeccionamos trazas para investigar fallos.

[Spring AI Evaluation](https://docs.spring.io/spring-ai/reference/1.1/api/testing.html)

---

[← Retrieval-Augmented Generation](03-rag.es.md) | [Índice](../../README.es.md) | [Observabilidad de IA →](05-observability.es.md)
