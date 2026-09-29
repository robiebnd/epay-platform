package zw.epay.core.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import zw.epay.core.domain.JournalEntry;
import zw.epay.core.domain.JournalLine;
import zw.epay.core.domain.LedgerTransaction;
import zw.epay.core.repository.JournalEntryRepository;
import zw.epay.core.repository.JournalLineRepository;
import zw.epay.core.repository.LedgerTransactionRepository;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LedgerPostingServiceTest {
    @Test
    void postingCreatesBalancedDebitAndCredit() {
        LedgerTransactionRepository transactions = mock(LedgerTransactionRepository.class);
        JournalEntryRepository journals = mock(JournalEntryRepository.class);
        JournalLineRepository lines = mock(JournalLineRepository.class);

        UUID txId = UUID.randomUUID();
        UUID journalId = UUID.randomUUID();
        when(transactions.save(any(LedgerTransaction.class))).thenAnswer(inv -> {
            LedgerTransaction tx = inv.getArgument(0);
            setId(tx, txId);
            return tx;
        });
        when(journals.save(any(JournalEntry.class))).thenAnswer(inv -> {
            JournalEntry entry = inv.getArgument(0);
            setId(entry, journalId);
            return entry;
        });

        LedgerPostingService service = new LedgerPostingService(transactions, journals, lines);

        UUID debit = UUID.randomUUID();
        UUID credit = UUID.randomUUID();
        var posted = service.post(
                "TEST_TRANSFER", "TEST-1", "Test posting", "TEST",
                debit, credit, new BigDecimal("100.00"), "USD");

        ArgumentCaptor<JournalLine> captor = ArgumentCaptor.forClass(JournalLine.class);
        verify(lines, times(2)).save(captor.capture());

        var captured = captor.getAllValues();
        BigDecimal debits = captured.stream()
                .filter(x -> "DEBIT".equals(x.getDirection()))
                .map(JournalLine::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credits = captured.stream()
                .filter(x -> "CREDIT".equals(x.getDirection()))
                .map(JournalLine::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertEquals(new BigDecimal("100.00"), debits);
        assertEquals(new BigDecimal("100.00"), credits);
        assertEquals(txId, posted.transactionId());
        assertEquals(journalId, posted.journalEntryId());
        assertNotEquals(debit, credit);
    }

    private static void setId(LedgerTransaction tx, UUID id) {
        try {
            var field = LedgerTransaction.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(tx, id);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void setId(JournalEntry entry, UUID id) {
        try {
            var field = JournalEntry.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(entry, id);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
