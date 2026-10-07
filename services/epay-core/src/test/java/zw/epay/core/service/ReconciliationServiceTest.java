package zw.epay.core.service;

import org.junit.jupiter.api.Test;
import zw.epay.core.repository.ReconciliationRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReconciliationServiceTest {

    @Test
    void balancedLedgerProducesNoIssues() {
        ReconciliationRepository repo = mock(ReconciliationRepository.class);

        var journal = mock(ReconciliationRepository.JournalBalanceRow.class);
        when(journal.getJournalId()).thenReturn(UUID.randomUUID());
        when(journal.getLineCount()).thenReturn(2L);
        when(journal.getDebitTotal()).thenReturn(new BigDecimal("100.00"));
        when(journal.getCreditTotal()).thenReturn(new BigDecimal("100.00"));

        var wallet = mock(ReconciliationRepository.WalletBalanceRow.class);
        when(wallet.getWalletId()).thenReturn(UUID.randomUUID());
        when(wallet.getWalletBalance()).thenReturn(new BigDecimal("100.00"));
        when(wallet.getLedgerBalance()).thenReturn(new BigDecimal("100.00"));

        when(repo.journalBalances()).thenReturn(List.of(journal));
        when(repo.walletBalances()).thenReturn(List.of(wallet));
        when(repo.countTransactions()).thenReturn(1L);
        when(repo.countJournalEntries()).thenReturn(1L);
        when(repo.countTransactionsWithoutJournal()).thenReturn(0L);
        when(repo.countJournalsWithoutTransaction()).thenReturn(0L);

        var result = new ReconciliationService(repo).reconcile();

        assertTrue(result.balanced());
        assertEquals(1, result.checkedTransactions());
        assertEquals(1, result.checkedJournalEntries());
        assertTrue(result.issues().isEmpty());
    }

    @Test
    void detectsUnbalancedJournalAndWalletMismatch() {
        ReconciliationRepository repo = mock(ReconciliationRepository.class);

        var journal = mock(ReconciliationRepository.JournalBalanceRow.class);
        UUID journalId = UUID.randomUUID();
        when(journal.getJournalId()).thenReturn(journalId);
        when(journal.getLineCount()).thenReturn(2L);
        when(journal.getDebitTotal()).thenReturn(new BigDecimal("100.00"));
        when(journal.getCreditTotal()).thenReturn(new BigDecimal("99.00"));

        var wallet = mock(ReconciliationRepository.WalletBalanceRow.class);
        UUID walletId = UUID.randomUUID();
        when(wallet.getWalletId()).thenReturn(walletId);
        when(wallet.getWalletBalance()).thenReturn(new BigDecimal("100.00"));
        when(wallet.getLedgerBalance()).thenReturn(new BigDecimal("99.00"));

        when(repo.journalBalances()).thenReturn(List.of(journal));
        when(repo.walletBalances()).thenReturn(List.of(wallet));
        when(repo.countTransactionsWithoutJournal()).thenReturn(0L);
        when(repo.countJournalsWithoutTransaction()).thenReturn(0L);

        var result = new ReconciliationService(repo).reconcile();

        assertFalse(result.balanced());
        assertEquals(2, result.issues().size());
        assertTrue(result.issues().stream().anyMatch(x -> "UNBALANCED_JOURNAL".equals(x.code())));
        assertTrue(result.issues().stream().anyMatch(x -> "WALLET_LEDGER_BALANCE_MISMATCH".equals(x.code())));
    }
}
