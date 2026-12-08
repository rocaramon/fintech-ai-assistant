package dev.fintech.assistant;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AssistantControllerConventionalV3 {
    private final AssistantServiceConventionalV3 assistant;
    private final DemoLedger ledger;
    private final PolicySearchV3 policies;

    public AssistantControllerConventionalV3(AssistantServiceConventionalV3 assistant, DemoLedger ledger, PolicySearchV3 policies) {
        this.assistant = assistant;
        this.ledger = ledger;
        this.policies = policies;
    }

    @PostMapping("/api/v3/assistant")
    public AssistantService.Answer ask(@Valid @RequestBody AssistantController.Request request) {
        var accountTools = ledger.forAccount(request.accountId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown demo account"));

        // V3 owns its memory instance.
        // Demo only: production must authorize the account and conversation first.
        String memoryId = request.accountId() + ":" + request.conversationId();

        try {
            return assistant.ask(request.question(), accountTools, memoryId, policies);
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Unable to obtain a validated model answer", ex);
        }
    }
}
