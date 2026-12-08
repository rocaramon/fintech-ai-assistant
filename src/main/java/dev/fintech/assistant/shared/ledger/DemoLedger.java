package dev.fintech.assistant.shared.ledger;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

import static dev.fintech.assistant.shared.ledger.Transaction.Status.*;
import static dev.fintech.assistant.shared.ledger.Transaction.Type.*;

@Component
public final class DemoLedger {
    private final Map<String, TransactionTools> accounts;

    public DemoLedger(Clock clock) {
        LocalDate asOf = LocalDate.now(clock);
        accounts = Map.of(
                "DEMO-001", new TransactionTools(asOf, primaryTransactions(asOf)),
                "DEMO-002", new TransactionTools(asOf, secondaryTransactions(asOf)));
    }

    public Optional<TransactionTools> forAccount(String accountId) {
        return Optional.ofNullable(accounts.get(accountId));
    }

    // Explicit fixtures: each row represents one transaction in this account.
    private static List<Transaction> primaryTransactions(LocalDate asOf) {
        return List.of(
            transaction(asOf, 1, "HEB Centro", "Groceries", PURCHASE, "225.00"),
            transaction(asOf, 2, "Amazon", "Shopping", PURCHASE, "980.90", DECLINED, "E001"),
            transaction(asOf, 3, "SPEI", "Transfer", SPEI_RECEIVED, "1500.00"),
            transaction(asOf, 4, "Starbucks", "Coffee", PURCHASE, "89.00"),
            transaction(asOf, 5, "Costco", "Groceries", PURCHASE, "2100.50"),
            transaction(asOf, 6, "HEB Gonzalitos", "Groceries", PURCHASE, "1320.00"),
            transaction(asOf, 7, "Taquería Norte", "Restaurants", PURCHASE, "365.50"),
            transaction(asOf, 8, "SPEI", "Transfer", SPEI_SENT, "700.00", PENDING, null),
            transaction(asOf, 9, "Walmart", "Groceries", PURCHASE, "575.30"),
            transaction(asOf, 10, "Uber", "Transport", PURCHASE, "110.00"),
            transaction(asOf, 11, "Netflix", "Subscription", PURCHASE, "219.00"),
            transaction(asOf, 12, "Gasolinera Centro", "Fuel", PURCHASE, "850.00"),
            transaction(asOf, 13, "ATM Centro", "Cash", ATM_WITHDRAWAL, "500.00"),
            transaction(asOf, 14, "Branch deposit", "Deposit", DEPOSIT, "3500.00"),
            transaction(asOf, 15, "Amazon", "Shopping", REFUND, "275.00"),
            transaction(asOf, 46, "HEB Centro", "Groceries", PURCHASE, "246.93"),
            transaction(asOf, 47, "Amazon", "Shopping", PURCHASE, "1002.83", DECLINED, "E005"),
            transaction(asOf, 48, "SPEI", "Transfer", SPEI_RECEIVED, "1521.93"),
            transaction(asOf, 49, "Starbucks", "Coffee", PURCHASE, "110.93"),
            transaction(asOf, 50, "Costco", "Groceries", PURCHASE, "2122.43"),
            transaction(asOf, 51, "HEB Gonzalitos", "Groceries", PURCHASE, "1341.93"),
            transaction(asOf, 52, "Taquería Norte", "Restaurants", PURCHASE, "387.43"),
            transaction(asOf, 53, "SPEI", "Transfer", SPEI_SENT, "721.93", PENDING, "E005"),
            transaction(asOf, 54, "Walmart", "Groceries", PURCHASE, "597.23"),
            transaction(asOf, 55, "Uber", "Transport", PURCHASE, "131.93"),
            transaction(asOf, 56, "Netflix", "Subscription", PURCHASE, "240.93"),
            transaction(asOf, 57, "Gasolinera Centro", "Fuel", PURCHASE, "871.93"),
            transaction(asOf, 58, "ATM Centro", "Cash", ATM_WITHDRAWAL, "521.93"),
            transaction(asOf, 59, "Branch deposit", "Deposit", DEPOSIT, "3521.93"),
            transaction(asOf, 60, "Amazon", "Shopping", REFUND, "296.93")
        );
    }

    private static List<Transaction> secondaryTransactions(LocalDate asOf) {
        return List.of(
            transaction(asOf, 16, "HEB Centro", "Groceries", PURCHASE, "232.31"),
            transaction(asOf, 17, "Amazon", "Shopping", PURCHASE, "988.21"),
            transaction(asOf, 18, "SPEI", "Transfer", SPEI_RECEIVED, "1507.31"),
            transaction(asOf, 19, "Starbucks", "Coffee", PURCHASE, "96.31"),
            transaction(asOf, 20, "Costco", "Groceries", PURCHASE, "2107.81"),
            transaction(asOf, 21, "HEB Gonzalitos", "Groceries", PURCHASE, "1327.31"),
            transaction(asOf, 22, "Taquería Norte", "Restaurants", PURCHASE, "372.81"),
            transaction(asOf, 23, "SPEI", "Transfer", SPEI_SENT, "707.31"),
            transaction(asOf, 24, "Walmart", "Groceries", PURCHASE, "582.61"),
            transaction(asOf, 25, "Uber", "Transport", PURCHASE, "117.31"),
            transaction(asOf, 26, "Netflix", "Subscription", PURCHASE, "226.31"),
            transaction(asOf, 27, "Gasolinera Centro", "Fuel", PURCHASE, "857.31"),
            transaction(asOf, 28, "ATM Centro", "Cash", ATM_WITHDRAWAL, "507.31"),
            transaction(asOf, 29, "Branch deposit", "Deposit", DEPOSIT, "3507.31"),
            transaction(asOf, 30, "Amazon", "Shopping", REFUND, "282.31"),
            transaction(asOf, 31, "HEB Centro", "Groceries", PURCHASE, "239.62"),
            transaction(asOf, 32, "Amazon", "Shopping", PURCHASE, "995.52", DECLINED, "E002"),
            transaction(asOf, 33, "SPEI", "Transfer", SPEI_RECEIVED, "1514.62"),
            transaction(asOf, 34, "Starbucks", "Coffee", PURCHASE, "103.62"),
            transaction(asOf, 35, "Starbucks", "Coffee", PURCHASE, "103.62"),
            transaction(asOf, 36, "HEB Gonzalitos", "Groceries", PURCHASE, "1334.62"),
            transaction(asOf, 37, "Taquería Norte", "Restaurants", PURCHASE, "380.12"),
            transaction(asOf, 38, "SPEI", "Transfer", SPEI_SENT, "714.62"),
            transaction(asOf, 39, "Walmart", "Groceries", PURCHASE, "589.92"),
            transaction(asOf, 40, "Uber", "Transport", PURCHASE, "124.62"),
            transaction(asOf, 41, "Netflix", "Subscription", PURCHASE, "233.62"),
            transaction(asOf, 42, "Gasolinera Centro", "Fuel", PURCHASE, "864.62"),
            transaction(asOf, 43, "ATM Centro", "Cash", ATM_WITHDRAWAL, "514.62"),
            transaction(asOf, 44, "Branch deposit", "Deposit", DEPOSIT, "3514.62"),
            transaction(asOf, 45, "Amazon", "Shopping", REFUND, "289.62")
        );
    }

    private static Transaction transaction(LocalDate asOf, int number, String merchant,
            String category, Transaction.Type type, String amount) {
        return transaction(asOf, number, merchant, category, type, amount, COMPLETED, null);
    }

    private static Transaction transaction(LocalDate asOf, int number, String merchant,
            String category, Transaction.Type type, String amount,
            Transaction.Status status, String error) {
        String provider = type == SPEI_RECEIVED || type == SPEI_SENT ? "Demo SPEI" : "Demo Bank";
        return new Transaction(String.format(Locale.ROOT, "TX%03d", number),
                type + " - " + merchant, merchant, category, type, new BigDecimal(amount),
                "MXN", timestamp(asOf, number), status, error, provider);
    }

    // Keep fixture dates relative to startup so the demo covers three calendar months.
    private static LocalDateTime timestamp(LocalDate asOf, int number) {
        if (number == 4) return asOf.minusDays(1).atTime(9, 0);
        // TX035 deliberately resembles TX034, two minutes later.
        if (number == 35) return timestamp(asOf, 34).plusMinutes(2);
        int index = number - 1;
        LocalDate first = asOf.minusMonths(2).withDayOfMonth(1);
        long days = ChronoUnit.DAYS.between(first, asOf);
        return asOf.minusDays(index * days / 59).atTime(10 + index % 8, index % 60);
    }
}
