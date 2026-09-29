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
        int checkedTransactions = 0;

        for (var row : reconciliation.journalBalances()) {
            checkedTransactions++;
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

        return new ReconciliationResponse(
                issues.isEmpty(),
                checkedTransactions,
                checkedTransactions,
                List.copyOf(issues));
    }
}
