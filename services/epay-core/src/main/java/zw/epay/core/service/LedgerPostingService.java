package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.JournalEntry;
import zw.epay.core.domain.JournalLine;
import zw.epay.core.domain.LedgerTransaction;
import zw.epay.core.repository.JournalEntryRepository;
import zw.epay.core.repository.JournalLineRepository;
import zw.epay.core.repository.LedgerTransactionRepository;
import zw.epay.core.repository.LedgerAccountRepository;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class LedgerPostingService {
    private final LedgerTransactionRepository transactions;
    private final JournalEntryRepository journals;
    private final JournalLineRepository lines;
    private final LedgerAccountRepository accounts;

    public LedgerPostingService(
            LedgerTransactionRepository transactions,
            JournalEntryRepository journals,
            JournalLineRepository lines,
            LedgerAccountRepository accounts) {
        this.transactions = transactions;
        this.journals = journals;
        this.lines = lines;
        this.accounts = accounts;
    }

    @Transactional
    public PostedJournal post(
            String transactionType,
            String reference,
            String description,
            String entryType,
            UUID debitAccountId,
            UUID creditAccountId,
            BigDecimal amount,
            String currencyCode) {

        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("INVALID_AMOUNT");
        }
        if (amount.scale() > 6) throw new IllegalArgumentException("AMOUNT_SCALE_EXCEEDED");
        if (transactionType == null || transactionType.isBlank()) throw new IllegalArgumentException("TRANSACTION_TYPE_REQUIRED");
        if (entryType == null || entryType.isBlank()) throw new IllegalArgumentException("ENTRY_TYPE_REQUIRED");

        if (debitAccountId.equals(creditAccountId)) {
            throw new IllegalArgumentException("LEDGER_ACCOUNTS_MUST_DIFFER");
        }
        if (currencyCode == null || currencyCode.length() != 3) {
            throw new IllegalArgumentException("INVALID_CURRENCY");
        }
        var debitAccount = accounts.findById(debitAccountId)
                .orElseThrow(() -> new IllegalArgumentException("DEBIT_LEDGER_ACCOUNT_NOT_FOUND"));
        var creditAccount = accounts.findById(creditAccountId)
                .orElseThrow(() -> new IllegalArgumentException("CREDIT_LEDGER_ACCOUNT_NOT_FOUND"));
        if (!currencyCode.equals(debitAccount.getCurrencyCode())
                || !currencyCode.equals(creditAccount.getCurrencyCode())) {
            throw new IllegalArgumentException("LEDGER_CURRENCY_MISMATCH");
        }

        String txNo = "TXN-" + token();
        LedgerTransaction tx = transactions.save(
                new LedgerTransaction(txNo, transactionType, reference));

        JournalEntry journal = journals.save(
                new JournalEntry(
                        "JRN-" + txNo,
                        tx.getId(),
                        reference,
                        description,
                        entryType));

        lines.save(new JournalLine(
                journal.getId(), debitAccountId, "DEBIT", amount, currencyCode, reference));
        lines.save(new JournalLine(
                journal.getId(), creditAccountId, "CREDIT", amount, currencyCode, reference));

        lines.flush();
        BigDecimal debits = lines.sumAmountByJournalEntryAndDirection(journal.getId(), "DEBIT");
        BigDecimal credits = lines.sumAmountByJournalEntryAndDirection(journal.getId(), "CREDIT");
        if (debits.compareTo(credits) != 0 || debits.compareTo(amount) != 0) {
            throw new IllegalStateException("UNBALANCED_LEDGER_JOURNAL");
        }

        return new PostedJournal(tx.getId(), tx.getTransactionNumber(), journal.getId());
    }

    private String token() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    public record PostedJournal(UUID transactionId, String transactionNumber, UUID journalEntryId) {}
}
