package dev.fintech.assistant;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import static dev.fintech.assistant.Transaction.Status.*;
import static dev.fintech.assistant.Transaction.Type.*;

@Component
final class DemoLedger {
    private final Map<String, TransactionTools> accounts;

    DemoLedger(Clock clock) {
        LocalDate asOf = LocalDate.now(clock);
        List<Transaction> primary = new ArrayList<>();
        List<Transaction> secondary = new ArrayList<>();
        generate(asOf, primary, secondary);
        accounts = Map.of("DEMO-001", new TransactionTools(asOf, primary),
                          "DEMO-002", new TransactionTools(asOf, secondary));
    }

    Optional<TransactionTools> forAccount(String accountId) {
        return Optional.ofNullable(accounts.get(accountId));
    }

    private record Entry(String merchant, String category, Transaction.Type type, int cents) {}

    private static final List<Entry> PATTERN = List.of(
            new Entry("HEB Centro", "Groceries", PURCHASE, 22500),
            new Entry("Amazon", "Shopping", PURCHASE, 98090),
            new Entry("SPEI", "Transfer", SPEI_RECEIVED, 150000),
            new Entry("Starbucks", "Coffee", PURCHASE, 8900),
            new Entry("Costco", "Groceries", PURCHASE, 210050),
            new Entry("HEB Gonzalitos", "Groceries", PURCHASE, 132000),
            new Entry("Taquería Norte", "Restaurants", PURCHASE, 36550),
            new Entry("SPEI", "Transfer", SPEI_SENT, 70000),
            new Entry("Walmart", "Groceries", PURCHASE, 57530),
            new Entry("Uber", "Transport", PURCHASE, 11000),
            new Entry("Netflix", "Subscription", PURCHASE, 21900),
            new Entry("Gasolinera Centro", "Fuel", PURCHASE, 85000),
            new Entry("ATM Centro", "Cash", ATM_WITHDRAWAL, 50000),
            new Entry("Branch deposit", "Deposit", DEPOSIT, 350000),
            new Entry("Amazon", "Shopping", REFUND, 27500));

    private static void generate(LocalDate asOf, List<Transaction> primary, List<Transaction> secondary) {
        LocalDate first = asOf.minusMonths(2).withDayOfMonth(1);
        long days = ChronoUnit.DAYS.between(first, asOf);
        for (int i = 0; i < 60; i++) {
            List<Transaction> result = (i < 15 || i >= 45) ? primary : secondary;
            Entry entry = PATTERN.get(i % PATTERN.size());
            var status = switch (i) {
                case 1, 31, 46 -> DECLINED;
                case 7, 52 -> PENDING;
                default -> COMPLETED;
            };
            String error = switch (i) {
                case 1 -> "E001";
                case 31 -> "E002";
                case 46, 52 -> "E005";
                default -> null;
            };
            LocalDateTime time = asOf.minusDays(i * days / 59).atTime(10 + i % 8, i % 60);
            if (i == 3) time = asOf.minusDays(1).atTime(9, 0);
            BigDecimal amount = BigDecimal.valueOf(entry.cents + (i / PATTERN.size()) * 731L, 2);
            String provider = entry.type == SPEI_RECEIVED || entry.type == SPEI_SENT ? "Demo SPEI" : "Demo Bank";
            if (i == 34) {
                addPossibleDuplicate(result, i);
                continue;
            }
            result.add(new Transaction(id(i), entry.type + " - " + entry.merchant, entry.merchant,
                    entry.category, entry.type, amount, "MXN", time, status, error, provider));
        }
    }

    private static void addPossibleDuplicate(List<Transaction> result, int index) {
        Transaction previous = result.getLast();
        result.add(new Transaction(id(index), previous.description(), previous.merchant(), previous.category(),
                previous.type(), previous.amount(), previous.currency(), previous.timestamp().plusMinutes(2),
                previous.status(), previous.errorCode(), previous.provider()));
    }

    private static String id(int index) {
        return String.format(Locale.ROOT, "TX%03d", index + 1);
    }

}
