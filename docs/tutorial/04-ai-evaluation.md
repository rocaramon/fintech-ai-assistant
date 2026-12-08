# 4. AI Evaluation (V4 / V4.1)

[Home](../../README.md) | [Español](04-ai-evaluation.es.md)

## Problem and concepts
A well-formed JSON response can still be wrong. Evaluation compares generated answers against expected behavior. Ground truth is the reference answer; deterministic checks validate specific fields while a semantic judge compares meaning.

## Shared dataset
[EvaluationDataset.java](../../src/test/java/dev/fintech/assistant/EvaluationDataset.java) contains six cases for V3.2:
| Case | Expected evidence |
|---|---|
| SPEI fee | 5 MXN |
| E001 | Insufficient available balance |
| E999 | Undocumented; review required |
| Exact transaction | TX002 |
| Latest declined purchase | TX002 |
| Mixed transaction and policy | TX002 and insufficient balance |

## V4: deterministic checks
![Deterministic evaluation](../diagrams/v4-deterministic-evals.svg)
[AssistantV3EvaluationTest.java](../../src/test/java/dev/fintech/assistant/AssistantV3EvaluationTest.java) checks an expected transaction ID when specified, an expected normalized text fragment when specified, and the review flag. An ID alone does not establish that merchant, amount or status are correct; text containment can miss negation or reject paraphrases.

```bash
mvn -Dtest=AssistantV3EvaluationTest -DrunEvals=true test
```

## V4.1: hybrid checks
![Hybrid evaluation with deterministic and semantic checks](../diagrams/v4.1-hybrid-evals.svg)
[AssistantV3HybridEvaluationTest.java](../../src/test/java/dev/fintech/assistant/AssistantV3HybridEvaluationTest.java) requires exact transaction IDs, review flag and a nonempty response. [LlmJudge.java](../../src/test/java/dev/fintech/assistant/LlmJudge.java) receives the question, reference and candidate text, and returns a structured boolean verdict and reason. Both checks must pass. The judge has no tools or memory and uses the same local model as the assistant.

```java
boolean pass = rules && verdict.correct();
```
```bash
mvn -Dtest=AssistantV3HybridEvaluationTest -DrunEvals=true test
```

| | V4 | V4.1 |
|---|---|---|
| Text | Selected fragments | Semantic comparison |
| IDs | Contains expected ID when specified | Exact list |
| Review flag | Yes | Yes |
| Extra model call | No | Yes |
| Main limitation | Shallow text checks | Judge can also err |

## Debug and observed results
In IntelliJ, run either test class with VM option -DrunEvals=true. Break at the deterministic matches/rules calculation and LlmJudge.evaluate. Inspect expected fields, actual fields, reference, candidate and reason.

In a recorded local run, each suite passed 5/6 cases. Both failed on "¿Cuál fue mi última compra rechazada?" with an empty ID list and the text "No se encontraron compras rechazadas recientes." Expected: TX002, Amazon, 980.90 MXN. Later runs passed without changes to business logic; the original root cause was not established.

## Limits and next step
Each suite generates independent candidate responses, so this is not a paired comparison on identical output. Six cases are a teaching dataset, not a statistically reliable benchmark. The judge is not independent and does not evaluate retrieval relevance or faithfulness separately. Conventional tests run with mvn verify using a scripted provider; live evaluations are opt-in. In V5 we inspect traces to investigate failures.

[Spring AI evaluation](https://docs.spring.io/spring-ai/reference/1.1/api/testing.html)

---

[← Retrieval-Augmented Generation](03-rag.md) | [Contents](../../README.md) | [AI Observability →](05-observability.md)
