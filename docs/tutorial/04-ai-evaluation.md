# Unit 04 · AI Evaluation

*Validate answer quality*

[Home](../../README.md) | [Español](04-ai-evaluation.es.md)

## Customer use case
**Customer:** “What was my latest declined purchase?”

**Reference:** Amazon, $980.90 MXN, TX002.

**Hypothetical candidate answer:** “Your latest declined purchase was at Amazon for $150 MXN”, with TX002 and human review set to false.

An answer can cite the correct transaction but report the wrong amount. The deterministic rule for this case may pass those fields; the semantic judge should detect the discrepancy. This example is hypothetical, not a recorded result.

## Problem and concepts
A well-formed JSON response can still be wrong. Evaluation compares generated answers against expected behavior. Ground truth is the reference answer; deterministic checks validate specific fields while a semantic judge compares meaning.

## Shared dataset
[EvaluationDataset.java](../../src/test/java/dev/fintech/assistant/evaluation/EvaluationDataset.java) contains six cases for the tool-based RAG service:
| Case | Expected evidence |
|---|---|
| SPEI fee | 5 MXN |
| E001 | Insufficient available balance |
| E999 | Undocumented; review required |
| Exact transaction | TX002 |
| Latest declined purchase | TX002 |
| Mixed transaction and policy | TX002 and insufficient balance |

## Deterministic checks
![Deterministic evaluation](../diagrams/v4-deterministic-evals.svg)
[DeterministicEvaluationTest.java](../../src/test/java/dev/fintech/assistant/evaluation/deterministic/DeterministicEvaluationTest.java) checks an expected transaction ID when specified, an expected normalized text fragment when specified, and the review flag. An ID alone does not establish that merchant, amount or status are correct; text containment can miss negation or reject paraphrases.

```bash
mvn -Dtest=DeterministicEvaluationTest -DrunEvals=true test
```

## Hybrid evaluation / LLM-as-a-Judge
![Hybrid evaluation with deterministic and semantic checks](../diagrams/v4.1-hybrid-evals.svg)
[HybridEvaluationTest.java](../../src/test/java/dev/fintech/assistant/evaluation/hybrid/HybridEvaluationTest.java) requires exact transaction IDs, review flag and a nonempty response. [LlmJudge.java](../../src/test/java/dev/fintech/assistant/evaluation/hybrid/LlmJudge.java) receives the question, reference and candidate text, and returns a structured boolean verdict and reason. Both checks must pass. The judge has no tools or memory and uses the same local model as the assistant.

```java
boolean pass = rules && verdict.correct();
```
```bash
mvn -Dtest=HybridEvaluationTest -DrunEvals=true test
```

| | Deterministic | Hybrid |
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
Each suite generates independent candidate responses, so this is not a paired comparison on identical output. Six cases are a teaching dataset, not a statistically reliable benchmark. The judge is not independent and does not evaluate retrieval relevance or faithfulness separately. Conventional tests run with mvn verify using a scripted provider; live evaluations are opt-in. In the observability chapter we inspect traces to investigate failures.

[Spring AI evaluation](https://docs.spring.io/spring-ai/reference/1.1/api/testing.html)

---

[← Retrieval-Augmented Generation](03-rag.md) | [Contents](../../README.md) | [AI Observability →](05-observability.md)
