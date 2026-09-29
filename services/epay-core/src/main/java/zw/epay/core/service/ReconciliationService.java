package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.ReconciliationIssueResponse;
import zw.epay.core.api.ReconciliationResponse;
import zw.epay.core.repository.ReconciliationRepository;

import java.util.ArrayList;
import java.util.List;

@Service
public class ReconciliationService {
    private final ReconciliationRepository reconciliation;

    public ReconciliationService(ReconciliationRepository reconciliation) {
        this.reconciliation = reconciliation;
    }

    @Transactional(readOnly = true)
    public ReconciliationResponse reconcile() {
        List<ReconciliationIssueResponse> issues = new ArrayList<>();

        var journals = reconciliation.journalBalances();
        int checkedTransactions = Math.toIntExact(reconciliation.countTransactions());
        int checkedJournalEntries = Math.toIntExact(reconciliation.countJournalEntries());

        for (var row : journals) {
            if (row.getLineCount() != 2) {
                issues.add(new ReconciliationIssueResponse(
                        "INVALID_JOURNAL_LINE_COUNT",
                        "JOURNAL_ENTRY",
                        row.getJournalId().toString(),
                        "A posted journal must contain exactly two lines"));
            }
            if (row.getDebitTotal() == null || row.getCreditTotal() == null
                    || row.getDebitTotal().compareTo(row.getCreditTotal()) != 0) {
                issues.add(new ReconciliationIssueResponse(
                        "UNBALANCED_JOURNAL",
                        "JOURNAL_ENTRY",
                        row.getJournalId().toString(),
                        "Debit and credit totals differ"));
            }
        }

        for (var row : reconciliation.walletBalances()) {
            if (row.getWalletBalance() == null || row.getLedgerBalance() == null
                    || row.getWalletBalance().compareTo(row.getLedgerBalance()) != 0) {
                issues.add(new ReconciliationIssueResponse(
                        "WALLET_LEDGER_BALANCE_MISMATCH",
                        "WALLET",
                        row.getWalletId().toString(),
                        "Wallet balance differs from customer ledger account balance"));
            }
        }

        long orphanTransactions = reconciliation.countTransactionsWithoutJournal();
        long orphanJournals = reconciliation.countJournalsWithoutTransaction();

        if (orphanTransactions > 0) {
            issues.add(new ReconciliationIssueResponse(
                    "TRANSACTION_WITHOUT_JOURNAL",
                    "TRANSACTION",
                    "COUNT:" + orphanTransactions,
                    "Ledger transaction has no journal entry"));
        }

        if (orphanJournals > 0) {
            issues.add(new ReconciliationIssueResponse(
                    "JOURNAL_WITHOUT_TRANSACTION",
                    "JOURNAL_ENTRY",
                    "COUNT:" + orphanJournals,
                    "Journal entry references a missing transaction"));
        }

        long orphanPayments = reconciliation.countPaymentsWithoutTransaction();
        if (orphanPayments > 0) {
            issues.add(new ReconciliationIssueResponse(
                    "PAYMENT_WITHOUT_TRANSACTION",
                    "PAYMENT",
                    "COUNT:" + orphanPayments,
                    "Payment references a missing ledger transaction"));
        }

        long orphanRefunds = reconciliation.countRefundsWithoutTransaction();
        if (orphanRefunds > 0) {
            issues.add(new ReconciliationIssueResponse(
                    "REFUND_WITHOUT_TRANSACTION",
                    "REFUND",
                    "COUNT:" + orphanRefunds,
                    "Refund references a missing ledger transaction"));
        }

        long paymentStatusMismatches = reconciliation.countPaymentTransactionStatusMismatches();
        if (paymentStatusMismatches > 0) {
            issues.add(new ReconciliationIssueResponse("PAYMENT_TRANSACTION_STATUS_MISMATCH", "PAYMENT", "COUNT:" + paymentStatusMismatches, "Payment status differs from its ledger transaction status"));
        }

        long refundStatusMismatches = reconciliation.countRefundTransactionStatusMismatches();
        if (refundStatusMismatches > 0) {
            issues.add(new ReconciliationIssueResponse("REFUND_TRANSACTION_STATUS_MISMATCH", "REFUND", "COUNT:" + refundStatusMismatches, "Refund status differs from its ledger transaction status"));
        }

        long currencyMismatches = reconciliation.countJournalCurrencyMismatches();
        if (currencyMismatches > 0) {
            issues.add(new ReconciliationIssueResponse(
                    "JOURNAL_CURRENCY_MISMATCH",
                    "JOURNAL_LINE",
                    "COUNT:" + currencyMismatches,
                    "Journal line currency differs from its ledger account currency"));
        }

        for (var paymentId : reconciliation.paymentJournalMismatches()) {
            issues.add(new ReconciliationIssueResponse(
                    "PAYMENT_JOURNAL_AMOUNT_MISMATCH",
                    "PAYMENT",
                    paymentId.toString(),
                    "Payment does not reconcile to exactly one balanced journal for its amount"));
        }

        for (var refundId : reconciliation.refundJournalMismatches()) {
            issues.add(new ReconciliationIssueResponse(
                    "REFUND_JOURNAL_AMOUNT_MISMATCH",
                    "REFUND",
                    refundId.toString(),
                    "Refund does not reconcile to exactly one balanced journal for its amount"));
        }

        return new ReconciliationResponse(
                issues.isEmpty(),
                checkedTransactions,
                checkedJournalEntries,
                List.copyOf(issues));
    }
}
