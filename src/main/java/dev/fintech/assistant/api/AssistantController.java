package dev.fintech.assistant.api;

import dev.fintech.assistant.memory.MemoryService;
import dev.fintech.assistant.observability.ObservabilityService;
import dev.fintech.assistant.rag.AdvisorRagService;
import dev.fintech.assistant.rag.ManualRagService;
import dev.fintech.assistant.rag.ToolBasedRagService;
import dev.fintech.assistant.shared.knowledge.PolicySearch;
import dev.fintech.assistant.shared.ledger.DemoLedger;
import dev.fintech.assistant.shared.ledger.TransactionTools;
import dev.fintech.assistant.shared.model.Answer;
import dev.fintech.assistant.toolcalling.ToolCallingService;
import jakarta.validation.Valid;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AssistantController {
    private final DemoLedger ledger;
    private final PolicySearch policies;
    private final ToolCallingService toolCalling;
    private final MemoryService memory;
    private final ManualRagService manualRag;
    private final AdvisorRagService advisorRag;
    private final ToolBasedRagService toolBasedRag;
    private final ObservabilityService observability;

    public AssistantController(DemoLedger ledger, PolicySearch policies, ToolCallingService toolCalling,
                               MemoryService memory, ManualRagService manualRag, AdvisorRagService advisorRag,
                               ToolBasedRagService toolBasedRag, ObservabilityService observability) {
        this.ledger = ledger;
        this.policies = policies;
        this.toolCalling = toolCalling;
        this.memory = memory;
        this.manualRag = manualRag;
        this.advisorRag = advisorRag;
        this.toolBasedRag = toolBasedRag;
        this.observability = observability;
    }

    @PostMapping("/api/v1/assistant")
    public Answer toolCalling(@Valid @RequestBody AssistantRequest request) {
        TransactionTools tools = accountTools(request);
        return modelAnswer(() -> toolCalling.ask(request.question(), tools));
    }

    @PostMapping("/api/v2/assistant")
    public Answer memory(@Valid @RequestBody AssistantRequest request) {
        TransactionTools tools = accountTools(request);
        return modelAnswer(() -> memory.ask(request.question(), tools, memoryId(request)));
    }

    @PostMapping("/api/v3/assistant")
    public Answer manualRag(@Valid @RequestBody AssistantRequest request) {
        TransactionTools tools = accountTools(request);
        return modelAnswer(() -> manualRag.ask(request.question(), tools, memoryId(request), policies));
    }

    @PostMapping("/api/v3.1/assistant")
    public Answer advisorRag(@Valid @RequestBody AssistantRequest request) {
        TransactionTools tools = accountTools(request);
        return modelAnswer(() -> advisorRag.ask(request.question(), tools, memoryId(request), policies));
    }

    @PostMapping("/api/v3.2/assistant")
    public Answer toolBasedRag(@Valid @RequestBody AssistantRequest request) {
        TransactionTools tools = accountTools(request);
        return modelAnswer(() -> toolBasedRag.ask(request.question(), tools, memoryId(request), policies));
    }

    @PostMapping("/api/v5/assistant")
    public Answer observability(@Valid @RequestBody AssistantRequest request) {
        TransactionTools tools = accountTools(request);
        return modelAnswer(() -> observability.ask(request.question(), tools, memoryId(request), policies));
    }

    private TransactionTools accountTools(AssistantRequest request) {
        return ledger.forAccount(request.accountId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown demo account"));
    }

    private String memoryId(AssistantRequest request) {
        return request.accountId() + ":" + request.conversationId();
    }

    private Answer modelAnswer(Supplier<Answer> call) {
        try {
            return call.get();
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to obtain a validated model answer", ex);
        }
    }
}
