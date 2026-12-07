package dev.fintech.assistant;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AssistantControllerV2 {
    private final AssistantServiceV2 assistant;
    private final DemoLedger ledger;

    public AssistantControllerV2(AssistantServiceV2 assistant, DemoLedger ledger) {
        this.assistant = assistant;
        this.ledger = ledger;
    }

    @PostMapping("/api/v2/assistant")
    public AssistantService.Answer ask(@Valid @RequestBody AssistantController.Request request) {
        var accountTools = ledger.forAccount(request.accountId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown demo account"));

        // MEMORY 4: Separate histories by account AND conversation.
        // Demo only: production must authorize the account and conversation first.
        String memoryId = request.accountId() + ":" + request.conversationId();

        try {
            return assistant.ask(request.question(), accountTools, memoryId);
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Unable to obtain a validated model answer", ex);
        }
    }
}
