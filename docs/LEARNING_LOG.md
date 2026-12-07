# Learning log — Applied AI in fintech

## 2026-12-07 — V1 and V2

This educational project uses synthetic MXN transactions, Java, Spring Boot, Spring AI and local Ollama/Qwen. Status labels distinguish observed behavior, implemented mitigations and validated results.

| Topic | Observation | Lesson / mitigation | Status |
|---|---|---|---|
| Tool calling | The model requested transaction tools through structured arguments. | Spring AI maps arguments to Java types and invokes methods; the ledger remains the source of financial facts. | Observed in debugger |
| Multiple tool calling | A question about HEB and Costco produced two tool calls in one assistant message. | One user request can trigger several tool executions. | Observed in debugger |
| Semantic errors | Qwen selected OLDEST for a latest-purchase query. | Describe sort semantics and test results against known fixtures. | Observed; mitigation pending validation |
| Invalid tool arguments | Qwen sent COMPLETED in Filter.type; Jackson rejected the enum before the tool method ran. | Distinguish type from status in @ToolParam descriptions. Do not silently coerce invalid financial filters. | Descriptions implemented; retest pending |
| Structured output | BeanOutputConverter received empty content for a V1 follow-up. | An output schema does not guarantee valid model output. Preserve format instructions, inspect raw text before conversion, and return a nonfinancial fallback for blank responses. | Mitigation implemented; retest pending |
| Chat memory | V2 answered a follow-up that failed in V1. | MessageChatMemoryAdvisor enriches requests with conversation history; V1 remains stateless. | Observed manually; isolation tests pending |
| Ambiguous intent | V1 lacked the context for a follow-up question. | Ask a clarifying question rather than guessing the intended query. An empty model response is a generation failure, not proof of ambiguous intent. | Prompt updated in both versions; retest pending |

## Current architecture

- V1: POST /api/v1/assistant, no chat history.
- V2: POST /api/v2/assistant, MessageWindowChatMemory (20 messages per conversation), MessageChatMemoryAdvisor, accountId:conversationId key.
- Both share TransactionTools and DemoLedger. Memory is local RAM and is lost when Spring Boot restarts.
- Both request structured JSON with BeanOutputConverter.getFormat(), inspect raw content, then convert and validate the answer. Blank content returns a generic Spanish demo fallback with no transaction IDs and requiresHumanReview=true. Nonblank invalid JSON and invalid citations still fail closed through the existing error handling.
- Account separation is a demo convention, not authentication or authorization. Production needs verified identity, access checks, retention controls and shared storage if scaled horizontally.

## Next validation

1. Compile and run existing tests.
2. Repeat a complete financial question in both versions.
3. Send a context-dependent follow-up to V1 and V2. V1 should request clarification or return the safe fallback; V2 should use the previous context and verify account facts via tools.
4. Repeat the follow-up with a different conversation or account; prior context must not leak.
5. Exercise empty and malformed outputs and invalid enum arguments with deterministic mocked model responses.
6. Proceed to RAG only after the basic behavior is understood.

No automated test run is claimed for the latest changes.
