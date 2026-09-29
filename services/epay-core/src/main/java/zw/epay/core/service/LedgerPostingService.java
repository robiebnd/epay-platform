package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.JournalEntry;
import zw.epay.core.domain.JournalLine;
import zw.epay.core.domain.LedgerTransaction;
import zw.epay.core.repository.JournalEntryRepository;
import zw.epay.core.repository.JournalLineRepository;
import zw.epay.core.repository.LedgerTransactionRepository;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class LedgerPostingService {
    private final LedgerTransactionRepository transactions;
    private final JournalEntryRepository journals;
    private final JournalLineRepository lines;

    public LedgerPostingService(
            LedgerTransactionRepository transactions,
            JournalEntryRepository journals,
            JournalLineRepository lines) {
        this.transactions = transactions;
        this.journals = journals;
        this.lines = lines;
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
        if (debitAccountId.equals(creditAccountId)) {
            throw new IllegalArgumentException("LEDGER_ACCOUNTS_MUST_DIFFER");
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

        return new PostedJournal(tx.getId(), tx.getTransactionNumber(), journal.getId());
    }

    private String token() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    public record PostedJournal(UUID transactionId, String transactionNumber, UUID journalEntryId) {}
}
