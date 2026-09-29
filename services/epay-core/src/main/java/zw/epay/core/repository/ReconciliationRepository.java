package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.JournalEntry;
import zw.epay.core.domain.JournalLine;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface ReconciliationRepository extends JpaRepository<JournalEntry, UUID> {

    @Query(value = """
        SELECT je.id AS journalId,
               je.transaction_id AS transactionId,
               COALESCE(SUM(CASE WHEN jl.direction='DEBIT' THEN jl.amount ELSE 0 END),0) AS debitTotal,
               COALESCE(SUM(CASE WHEN jl.direction='CREDIT' THEN jl.amount ELSE 0 END),0) AS creditTotal,
               COUNT(jl.id) AS lineCount
        FROM epay_ledger.journal_entries je
        LEFT JOIN epay_ledger.journal_lines jl ON jl.journal_entry_id=je.id
        GROUP BY je.id, je.transaction_id
        ORDER BY je.created_at DESC
        """, nativeQuery = true)
    List<JournalBalanceRow> journalBalances();

    @Query(value = "SELECT COUNT(*) FROM epay_ledger.transactions", nativeQuery = true)
    long countTransactions();

    @Query(value = "SELECT COUNT(*) FROM epay_ledger.journal_entries", nativeQuery = true)
    long countJournalEntries();

    @Query(value = """
        SELECT COUNT(*)
        FROM epay_ledger.transactions t
        LEFT JOIN epay_ledger.journal_entries je ON je.transaction_id=t.id
        WHERE je.id IS NULL
        """, nativeQuery = true)
    long countTransactionsWithoutJournal();

    @Query(value = """
        SELECT COUNT(*)
        FROM epay_ledger.journal_entries je
        LEFT JOIN epay_ledger.transactions t ON t.id=je.transaction_id
        WHERE t.id IS NULL
        """, nativeQuery = true)
    long countJournalsWithoutTransaction();

    @Query(value = """
        SELECT COUNT(*)
        FROM epay_payment.payments p
        LEFT JOIN epay_ledger.transactions t ON t.id=p.transaction_id
        WHERE t.id IS NULL
        """, nativeQuery = true)
    long countPaymentsWithoutTransaction();

    @Query(value = """
        SELECT COUNT(*)
        FROM epay_payment.refunds r
        LEFT JOIN epay_ledger.transactions t ON t.id=r.transaction_id
        WHERE t.id IS NULL
        """, nativeQuery = true)
    long countRefundsWithoutTransaction();

    @Query(value = """
        SELECT COUNT(*)
        FROM epay_ledger.journal_lines jl
        JOIN epay_ledger.accounts a ON a.id=jl.ledger_account_id
        WHERE jl.currency_code <> a.currency_code
        """, nativeQuery = true)
    long countJournalCurrencyMismatches();

    @Query(value = """
        SELECT COUNT(*)
        FROM epay_payment.payments p
        JOIN epay_ledger.transactions t ON t.id=p.transaction_id
        WHERE p.status <> t.status
        """, nativeQuery = true)
    long countPaymentTransactionStatusMismatches();

    @Query(value = """
        SELECT COUNT(*)
        FROM epay_payment.refunds r
        JOIN epay_ledger.transactions t ON t.id=r.transaction_id
        WHERE r.status <> t.status
        """, nativeQuery = true)
    long countRefundTransactionStatusMismatches();

    @Query(value = """
        SELECT p.id
        FROM epay_payment.payments p
        JOIN epay_ledger.transactions t ON t.id=p.transaction_id
        LEFT JOIN epay_ledger.journal_entries je ON je.transaction_id=t.id
        LEFT JOIN epay_ledger.journal_lines jl ON jl.journal_entry_id=je.id
        GROUP BY p.id, p.amount
        HAVING COUNT(DISTINCT je.id) <> 1
            OR COALESCE(SUM(CASE WHEN jl.direction='DEBIT' THEN jl.amount ELSE 0 END),0) <> p.amount
            OR COALESCE(SUM(CASE WHEN jl.direction='CREDIT' THEN jl.amount ELSE 0 END),0) <> p.amount
        """, nativeQuery = true)
    List<UUID> paymentJournalMismatches();

    @Query(value = """
        SELECT r.id
        FROM epay_payment.refunds r
        JOIN epay_ledger.transactions t ON t.id=r.transaction_id
        LEFT JOIN epay_ledger.journal_entries je ON je.transaction_id=t.id
        LEFT JOIN epay_ledger.journal_lines jl ON jl.journal_entry_id=je.id
        GROUP BY r.id, r.amount
        HAVING COUNT(DISTINCT je.id) <> 1
            OR COALESCE(SUM(CASE WHEN jl.direction='DEBIT' THEN jl.amount ELSE 0 END),0) <> r.amount
            OR COALESCE(SUM(CASE WHEN jl.direction='CREDIT' THEN jl.amount ELSE 0 END),0) <> r.amount
        """, nativeQuery = true)
    List<UUID> refundJournalMismatches();

    @Query(value = """
        SELECT w.wallet_id AS walletId,
               w.ledger_balance AS walletBalance,
               COALESCE(SUM(CASE WHEN jl.direction='CREDIT' THEN jl.amount ELSE -jl.amount END),0) AS ledgerBalance
        FROM epay_wallet.wallet_balances w
        JOIN epay_wallet.wallets wa ON wa.id=w.wallet_id
        JOIN epay_ledger.accounts a ON a.owner_id=wa.owner_id AND a.currency_code=wa.currency_code AND a.owner_type='CUSTOMER'
        LEFT JOIN epay_ledger.journal_lines jl ON jl.ledger_account_id=a.id
        GROUP BY w.wallet_id,w.ledger_balance
        """, nativeQuery = true)
    List<WalletBalanceRow> walletBalances();

    interface WalletBalanceRow {
        UUID getWalletId();
        BigDecimal getWalletBalance();
        BigDecimal getLedgerBalance();
    }

    interface JournalBalanceRow {
        UUID getJournalId();
        UUID getTransactionId();
        BigDecimal getDebitTotal();
        BigDecimal getCreditTotal();
        long getLineCount();
    }
}
