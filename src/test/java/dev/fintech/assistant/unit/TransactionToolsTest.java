package dev.fintech.assistant.unit;

import dev.fintech.assistant.shared.ledger.DemoLedger;
import dev.fintech.assistant.shared.ledger.Transaction;
import dev.fintech.assistant.shared.ledger.TransactionTools;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

import static dev.fintech.assistant.shared.ledger.Transaction.Status.*;
import static dev.fintech.assistant.shared.ledger.Transaction.Type.*;
import static dev.fintech.assistant.shared.ledger.TransactionTools.*;
import static org.assertj.core.api.Assertions.assertThat;

class TransactionToolsTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-06T18:00:00Z"), ZoneId.of("America/Monterrey"));
    private final TransactionTools tools = new DemoLedger(clock).forAccount("DEMO-001").orElseThrow();
    private final Filter any = new Filter(null, null, null, null, null, null, null, null);

    @Test
    void datasetIsRepeatableWithUniqueIdsAndThreeCalendarMonths() {
        var rows = tools.searchTransactions(any, null, null);
        assertThat(rows).hasSize(30).isEqualTo(new DemoLedger(clock).forAccount("DEMO-001").orElseThrow().searchTransactions(any, null, null));
        assertThat(rows).extracting(Transaction::id).doesNotHaveDuplicates();
        assertThat(rows.getFirst().timestamp().toLocalDate()).isEqualTo(LocalDate.of(2026, 12, 6));
        assertThat(rows.getLast().timestamp().toLocalDate()).isEqualTo(LocalDate.of(2026, 10, 1));
    }

    @Test
    void secondAccountHasDisjointEvidenceForEveryTool() {
        var other = new DemoLedger(clock).forAccount("DEMO-002").orElseThrow();
        var primaryIds = tools.searchTransactions(any, null, null).stream().map(Transaction::id).toList();
        assertThat(other.getTransactionById("TX001")).isEmpty();
        assertThat(tools.getTransactionById("TX016")).isEmpty();
        assertThat(other.searchTransactions(any, null, null)).hasSize(30)
                .extracting(Transaction::id).doesNotContainAnyElementsOf(primaryIds);
        var totals = other.getTransactionSummary(any, Group.ALL).get("ALL");
        assertThat(totals.transactionIds()).hasSize(30).doesNotContainAnyElementsOf(primaryIds);
    }

    @Test
    void combinesInclusiveFiltersAndPartialMerchant() {
        var day = LocalDate.of(2026, 12, 6);
        var amount = new BigDecimal("225.00");
        var filter = new Filter("hEb", "groceries", PURCHASE, COMPLETED, day, day, amount, amount);
        assertThat(tools.searchTransactions(filter, Sort.NEWEST, 1)).extracting(Transaction::id).containsExactly("TX001");
    }

    @Test
    void returnsLargestCompletedPurchasesFirst() {
        var purchases = new Filter(null, null, PURCHASE, COMPLETED, null, null, null, null);
        var top = tools.searchTransactions(purchases, Sort.HIGHEST_AMOUNT, 5);
        assertThat(top).hasSize(5);
        assertThat(top).extracting(Transaction::amount).isSortedAccordingTo(java.util.Comparator.reverseOrder());
        assertThat(top.getFirst().id()).isEqualTo("TX050");
    }

    @Test
    void reportsKnownIncomeAndRefundsSeparately() {
        var spei = new Filter(null, null, SPEI_RECEIVED, null, null, null, null, null);
        var totals = tools.getTransactionSummary(spei, Group.ALL).get("ALL");
        assertThat(totals.count()).isEqualTo(2);
        assertThat(totals.settledIncome()).isEqualByComparingTo("3021.93");
        assertThat(totals.averageAmount()).isEqualByComparingTo("1510.97");
        var amazon = new Filter("Amazon", null, null, null, null, null, null, null);
        var amazonTotals = tools.getTransactionSummary(amazon, null).get("ALL");
        assertThat(amazonTotals.settledExpenses()).isZero();
        assertThat(amazonTotals.settledRefunds()).isEqualByComparingTo("571.93");
    }

    @Test
    void unsettledAmountsNeverContributeToSpending() {
        for (var status : java.util.List.of(PENDING, DECLINED)) {
            var filter = new Filter(null, null, null, status, null, null, null, null);
            var totals = tools.getTransactionSummary(filter, null).get("ALL");
            assertThat(totals.faceValueTotal()).isPositive();
            assertThat(totals.settledExpenses()).isZero();
        }
    }

    @Test
    void groupsByMonthAndHandlesMissingEvidence() {
        assertThat(tools.getTransactionSummary(any, Group.MONTH)).containsOnlyKeys("2026-10", "2026-11", "2026-12");
        assertThat(tools.getTransactionById("TX999")).isEmpty();
        assertThat(tools.getTransactionById("tx002").getFirst().errorCode()).isEqualTo("E001");
        var absent = new Filter("missing", null, null, null, null, null, null, null);
        assertThat(tools.getTransactionSummary(absent, null)).isEmpty();
    }
}
