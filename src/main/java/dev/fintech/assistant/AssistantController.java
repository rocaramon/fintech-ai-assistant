package dev.fintech.assistant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AssistantController {
    public record Request(@NotBlank @Size(max = 128) String conversationId,
                          @NotBlank @Size(max = 128) String accountId,
                          @NotBlank @Size(max = 4000) String question) {}

    private final AssistantService assistant;

    private final DemoLedger ledger;

    public AssistantController(AssistantService assistant, DemoLedger ledger) {
        this.ledger = ledger;
        this.assistant = assistant;
    }

    @PostMapping("/api/v1/assistant")
    public AssistantService.Answer ask(@Valid @RequestBody Request request) {
        var accountTools = ledger.forAccount(request.accountId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown demo account"));
        try {
            return assistant.ask(request.question(), accountTools);
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to obtain a validated model answer", ex);
        }
    }
}
