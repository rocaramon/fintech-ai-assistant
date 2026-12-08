package dev.fintech.assistant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssistantRequest(@NotBlank @Size(max = 128) String conversationId,
                               @NotBlank @Size(max = 128) String accountId,
                               @NotBlank @Size(max = 4000) String question) {}
