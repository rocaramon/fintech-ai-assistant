# Fintech AI Assistant

Ask one question in English or Spanish about a simulated MXN ledger. Spring AI exposes three read-only transaction tools to the configured chat model. The application keeps 60 transactions in memory and accepts independent questions at `POST /api/v1/assistant`. The required `accountId` selects one of two fictional accounts, DEMO-001 and DEMO-002, with 30 transactions each. The backend resolves the account before calling the model and supplies tools bound to its immutable ledger. Either demo account can be selected by any caller. The conversation ID is reserved for the chat memory phase.

## Run locally

Open `pom.xml` in IntelliJ IDEA. Select JDK 21 for the project and Maven runner, reload Maven, and run `dev.fintech.assistant.FintechApplication`. From a terminal with Java 21 selected, run `mvn spring-boot:run`.

The default profile, `ollama`, expects a running Ollama service at `http://localhost:11434` with a tool-capable model already available. The default model is `qwen2.5:7b`. Set `OLLAMA_BASE_URL` and `OLLAMA_CHAT_MODEL` to use an existing deployment. Automatic model downloads are disabled.

To use OpenAI, select the `openai` Spring profile and set `OPENAI_API_KEY` in the run environment. Optionally set `OPENAI_CHAT_MODEL` (default `gpt-4o-mini`). Questions and matching transaction evidence are sent to the selected provider.

## Try it in Postman

Send a POST to `http://localhost:8080/api/v1/assistant` with **Body → raw → JSON**.

```json
{
  "accountId": "DEMO-001",
  "conversationId": "demo-001",
  "question": "¿Cuándo hice mi última compra en HEB?"
}
```

The newest completed HEB purchase is TX001 for MXN 225.00 at HEB Centro on the snapshot date. Check the answer and its transaction IDs against that fixture. For a summary, try “How much did I receive via SPEI?” The two incoming transfers for DEMO-001 total MXN 3,021.93.

## Read the implementation

Start with `AssistantService.ask`. Its system prompt supplies the snapshot date, accounting rules and evidence instructions. Spring AI derives tool schemas from `TransactionTools` and makes them available through `ChatClient`. The model can request a tool by name and supply JSON arguments. Spring AI invokes the Java method and passes its result back to the model. The final call to `entity(Answer.class)` requests and parses the structured response. The service checks required fields and verifies that cited IDs belong to the selected account. Model selection of filters and factual accuracy of the final prose require evaluation with a real model.

`DemoLedger` generates the same history for a given startup date in America/Monterrey, covering the current calendar month and the two preceding months. A running instance keeps this snapshot. Completed purchases, outgoing SPEI transfers and cash withdrawals count as expenses. Completed deposits and incoming SPEI transfers count as income. Refunds have a separate total. Declined and pending amounts only contribute to the face value of matching records. All arithmetic uses BigDecimal, and averages are rounded half up to cents.

## Verify

Run `mvn verify` with Java 21 to compile, test and package the executable JAR. `TransactionToolsTest` uses a fixed clock. `AssistantApiTest` boots the Ollama profile, calls the endpoint through MockMvc and scripts the provider response on a loopback HTTP server. Its assertions cover tool registration, execution, return of ledger evidence, structured output and request validation. These tests run without model weights or API credentials.

Spring references: [Tool calling](https://docs.spring.io/spring-ai/reference/1.1/api/tools.html) and [Spring Boot 3.5.16 release](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/).
