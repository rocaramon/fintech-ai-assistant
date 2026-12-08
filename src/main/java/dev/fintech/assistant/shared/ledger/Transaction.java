package dev.fintech.assistant.shared.ledger;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Transaction(String id, String description, String merchant, String category, Type type,
                          BigDecimal amount, String currency, LocalDateTime timestamp, Status status,
                          String errorCode, String provider) {
    public enum Flow { EXPENSE, INCOME, REFUND }

    public enum Type {
        PURCHASE(Flow.EXPENSE), SPEI_SENT(Flow.EXPENSE), ATM_WITHDRAWAL(Flow.EXPENSE),
        SPEI_RECEIVED(Flow.INCOME), DEPOSIT(Flow.INCOME), REFUND(Flow.REFUND);

        final Flow flow;

        Type(Flow flow) {
            this.flow = flow;
        }
    }

    public enum Status { COMPLETED, DECLINED, PENDING }
}
