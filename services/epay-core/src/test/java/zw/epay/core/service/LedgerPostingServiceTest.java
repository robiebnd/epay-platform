package zw.epay.core.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import zw.epay.core.domain.JournalEntry;
import zw.epay.core.domain.JournalLine;
import zw.epay.core.domain.LedgerTransaction;
import zw.epay.core.repository.JournalEntryRepository;
import zw.epay.core.repository.JournalLineRepository;
import zw.epay.core.repository.LedgerTransactionRepository;
import zw.epay.core.repository.LedgerAccountRepository;
import zw.epay.core.domain.LedgerAccount;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class LedgerPostingServiceTest {
    @Test
    void postingCreatesBalancedDebitAndCredit() {
        LedgerTransactionRepository transactions = mock(LedgerTransactionRepository.class);
        JournalEntryRepository journals = mock(JournalEntryRepository.class);
        JournalLineRepository lines = mock(JournalLineRepository.class);
        LedgerAccountRepository accounts = mock(LedgerAccountRepository.class);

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

        UUID debit = UUID.randomUUID();
        UUID credit = UUID.randomUUID();
        LedgerAccount debitAccount = new LedgerAccount("A-DEBIT", "Debit", "LIABILITY", "CUSTOMER", UUID.randomUUID(), "USD");
        LedgerAccount creditAccount = new LedgerAccount("A-CREDIT", "Credit", "LIABILITY", "CUSTOMER", UUID.randomUUID(), "USD");
        setId(debitAccount, debit);
        setId(creditAccount, credit);
        when(accounts.findById(debit)).thenReturn(java.util.Optional.of(debitAccount));
        when(accounts.findById(credit)).thenReturn(java.util.Optional.of(creditAccount));
        when(lines.sumAmountByJournalEntryAndDirection(any(UUID.class), eq("DEBIT"))).thenReturn(new BigDecimal("100.00"));
        when(lines.sumAmountByJournalEntryAndDirection(any(UUID.class), eq("CREDIT"))).thenReturn(new BigDecimal("100.00"));

        LedgerPostingService service = new LedgerPostingService(transactions, journals, lines, accounts);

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

    private static void setId(LedgerAccount account, UUID id) {
        try {
            var field = LedgerAccount.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(account, id);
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
