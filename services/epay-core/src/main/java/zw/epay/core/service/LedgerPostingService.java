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

        return postBalanced(
                transactionType,
                reference,
                description,
                entryType,
                java.util.List.of(
                        new PostingLine(debitAccountId, "DEBIT", amount),
                        new PostingLine(creditAccountId, "CREDIT", amount)
                ),
                currencyCode);
    }

    @Transactional
    public PostedJournal postBalanced(
            String transactionType,
            String reference,
            String description,
            String entryType,
            java.util.List<PostingLine> postingLines,
            String currencyCode) {

        if (postingLines == null || postingLines.size() < 2) {
            throw new IllegalArgumentException("LEDGER_LINES_REQUIRED");
        }
        if (currencyCode == null || currencyCode.length() != 3) {
            throw new IllegalArgumentException("INVALID_CURRENCY");
        }
        if (transactionType == null || transactionType.isBlank()) {
            throw new IllegalArgumentException("TRANSACTION_TYPE_REQUIRED");
        }
        if (entryType == null || entryType.isBlank()) {
            throw new IllegalArgumentException("ENTRY_TYPE_REQUIRED");
        }

        BigDecimal debits = BigDecimal.ZERO;
        BigDecimal credits = BigDecimal.ZERO;

        for (PostingLine postingLine : postingLines) {
            if (postingLine == null || postingLine.accountId() == null
                    || postingLine.amount() == null || postingLine.amount().signum() <= 0) {
                throw new IllegalArgumentException("INVALID_LEDGER_LINE");
            }
            if (postingLine.amount().scale() > 6) {
                throw new IllegalArgumentException("AMOUNT_SCALE_EXCEEDED");
            }
            if (!"DEBIT".equals(postingLine.direction()) && !"CREDIT".equals(postingLine.direction())) {
                throw new IllegalArgumentException("INVALID_LEDGER_DIRECTION");
            }

            var account = accounts.findById(postingLine.accountId())
                    .orElseThrow(() -> new IllegalArgumentException("LEDGER_ACCOUNT_NOT_FOUND"));
            if (!currencyCode.equals(account.getCurrencyCode())) {
                throw new IllegalArgumentException("LEDGER_CURRENCY_MISMATCH");
            }

            if ("DEBIT".equals(postingLine.direction())) debits = debits.add(postingLine.amount());
            else credits = credits.add(postingLine.amount());
        }

        if (debits.signum() <= 0 || debits.compareTo(credits) != 0) {
            throw new IllegalStateException("UNBALANCED_LEDGER_JOURNAL");
        }

        String txNo = "TXN-" + token();
        LedgerTransaction tx = transactions.save(new LedgerTransaction(txNo, transactionType, reference));
        JournalEntry journal = journals.save(new JournalEntry(
                "JRN-" + txNo, tx.getId(), reference, description, entryType));

        for (PostingLine postingLine : postingLines) {
            lines.save(new JournalLine(
                    journal.getId(),
                    postingLine.accountId(),
                    postingLine.direction(),
                    postingLine.amount(),
                    currencyCode,
                    reference));
        }

        lines.flush();
        BigDecimal postedDebits = lines.sumAmountByJournalEntryAndDirection(journal.getId(), "DEBIT");
        BigDecimal postedCredits = lines.sumAmountByJournalEntryAndDirection(journal.getId(), "CREDIT");
        if (postedDebits.compareTo(postedCredits) != 0 || postedDebits.compareTo(debits) != 0) {
            throw new IllegalStateException("UNBALANCED_LEDGER_JOURNAL");
        }

        return new PostedJournal(tx.getId(), tx.getTransactionNumber(), journal.getId());
    }

    private String token() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    public record PostingLine(UUID accountId, String direction, BigDecimal amount) {}

    public record PostedJournal(UUID transactionId, String transactionNumber, UUID journalEntryId) {}
}
