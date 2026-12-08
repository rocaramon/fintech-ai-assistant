package dev.fintech.assistant.shared.model;

import java.util.List;

public record Answer(String answer, List<String> transactionIds, Boolean requiresHumanReview) {}
