package dev.fintech.assistant.shared.ledger;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class TransactionTools {
    private final List<Transaction> ledger;
    private final LocalDate asOf;

    TransactionTools(LocalDate asOf, List<Transaction> ledger) {
        this.asOf = asOf;
        this.ledger = List.copyOf(ledger);
    }

    public LocalDate asOf() {
        return asOf;
    }

    public enum Sort { NEWEST, OLDEST, HIGHEST_AMOUNT, LOWEST_AMOUNT }
    public enum Group { ALL, MONTH, CATEGORY, MERCHANT, TYPE, STATUS }
    public record Filter(@ToolParam(required = false) String merchant,
                         @ToolParam(required = false) String category,
                         @ToolParam(description = """
                                 Transaction operation type.
                                 Allowed values: PURCHASE, SPEI_SENT, SPEI_RECEIVED,
                                 REFUND, ATM_WITHDRAWAL, DEPOSIT.
                                 Never use COMPLETED, PENDING or DECLINED as a type.
                                 """, required = false)
                         Transaction.Type type,
                         @ToolParam(description = """
                                 Transaction processing status.
                                 Allowed values: COMPLETED, PENDING, DECLINED.
                                 COMPLETED is a status, not a transaction type.
                                 """, required = false)
                         Transaction.Status status,
                         @ToolParam(required = false) LocalDate fromDate,
                         @ToolParam(required = false) LocalDate toDate,
                         @ToolParam(required = false) BigDecimal minAmount,
                         @ToolParam(required = false) BigDecimal maxAmount) {
        boolean matches(Transaction t) {
            LocalDate day = t.timestamp().toLocalDate();
            return (merchant == null || t.merchant().toLowerCase(Locale.ROOT).contains(merchant.toLowerCase(Locale.ROOT)))
                    && (category == null || t.category().equalsIgnoreCase(category))
                    && (type == null || t.type() == type) && (status == null || t.status() == status)
                    && (fromDate == null || !day.isBefore(fromDate)) && (toDate == null || !day.isAfter(toDate))
                    && (minAmount == null || t.amount().compareTo(minAmount) >= 0)
                    && (maxAmount == null || t.amount().compareTo(maxAmount) <= 0);
        }
    }

    @Tool(description = "Look up an exact transaction ID. An empty list means the ID does not exist.")
    public List<Transaction> getTransactionById(String id) {
        return ledger.stream().filter(t -> t.id().equalsIgnoreCase(id)).toList();
    }

    @Tool(description = "Find transaction evidence. Merchant is a case-insensitive substring. Dates (YYYY-MM-DD) and amounts are inclusive. For actual purchases use PURCHASE and COMPLETED. Defaults: newest, up to 60 rows.")
    public List<Transaction> searchTransactions(Filter filter, @ToolParam(required = false) Sort sort,
                                                @ToolParam(required = false) Integer limit) {
        Comparator<Transaction> byDate = Comparator.comparing(Transaction::timestamp);
        Comparator<Transaction> byAmount = Comparator.comparing(Transaction::amount);
        var order = switch (sort == null ? Sort.NEWEST : sort) {
            case NEWEST -> byDate.reversed();
            case OLDEST -> byDate;
            case HIGHEST_AMOUNT -> byAmount.reversed();
            case LOWEST_AMOUNT -> byAmount;
        };
        return ledger.stream().filter(filter::matches).sorted(order.thenComparing(Transaction::id))
                .limit(limit == null ? ledger.size() : Math.clamp(limit, 0, ledger.size())).toList();
    }

    public record Totals(int count, BigDecimal faceValueTotal, BigDecimal averageAmount,
                         BigDecimal settledExpenses, BigDecimal settledIncome, BigDecimal settledRefunds,
                         List<String> transactionIds) {}

    @Tool(description = "Calculate exact MXN totals, counts and averages over all matching rows, optionally grouped. For spending, income or refunds filter COMPLETED. faceValueTotal and averageAmount include every matched row regardless of status. Empty groups mean zero matches.")
    public Map<String, Totals> getTransactionSummary(Filter filter, @ToolParam(required = false) Group groupBy) {
        Group group = groupBy == null ? Group.ALL : groupBy;
        return ledger.stream().filter(filter::matches).collect(Collectors.groupingBy(t -> switch (group) {
            case ALL -> "ALL";
            case MONTH -> YearMonth.from(t.timestamp()).toString();
            case CATEGORY -> t.category();
            case MERCHANT -> t.merchant();
            case TYPE -> t.type().name();
            case STATUS -> t.status().name();
        }, TreeMap::new, Collectors.collectingAndThen(Collectors.toList(), TransactionTools::totals)));
    }

    private static Totals totals(List<Transaction> rows) {
        BigDecimal total = rows.stream().map(Transaction::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Totals(rows.size(), total, total.divide(BigDecimal.valueOf(rows.size()), 2, RoundingMode.HALF_UP),
                settled(rows, Transaction.Flow.EXPENSE), settled(rows, Transaction.Flow.INCOME),
                settled(rows, Transaction.Flow.REFUND), rows.stream().map(Transaction::id).toList());
    }

    private static BigDecimal settled(List<Transaction> rows, Transaction.Flow flow) {
        return rows.stream().filter(t -> t.status() == Transaction.Status.COMPLETED && t.type().flow == flow)
                .map(Transaction::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
