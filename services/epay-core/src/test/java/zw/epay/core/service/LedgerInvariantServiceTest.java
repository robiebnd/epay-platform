package zw.epay.core.service;

import org.junit.jupiter.api.Test;
import zw.epay.core.domain.WalletBalance;
import zw.epay.core.domain.LedgerAccount;
import zw.epay.core.repository.JournalLineRepository;
import zw.epay.core.repository.LedgerAccountRepository;
import zw.epay.core.repository.WalletBalanceRepository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class LedgerInvariantServiceTest {

    @Test
    void acceptsMatchingWalletAndLedgerBalance() {
        var lines = mock(JournalLineRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var balances = mock(WalletBalanceRepository.class);

        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();

        var balance = new WalletBalance(walletId);
        balance.credit(new BigDecimal("100.00"));

        var account = new LedgerAccount("ACC-1", "Customer", "LIABILITY",
                "CUSTOMER", customerId, "USD");
        setId(account, accountId);

        when(balances.findByWalletId(walletId)).thenReturn(Optional.of(balance));
        when(accounts.findByOwnerIdAndCurrencyCode(customerId, "USD"))
                .thenReturn(Optional.of(account));
        when(lines.calculateNetBalance(accountId, "USD"))
                .thenReturn(new BigDecimal("100.00"));

        new LedgerInvariantService(lines, accounts, balances)
                .verifyWalletBalance(customerId, walletId, "USD");

        verify(lines).calculateNetBalance(accountId, "USD");
    }

    @Test
    void rejectsWalletLedgerMismatch() {
        var lines = mock(JournalLineRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var balances = mock(WalletBalanceRepository.class);

        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();

        var balance = new WalletBalance(walletId);
        balance.credit(new BigDecimal("100.00"));

        var account = new LedgerAccount("ACC-2", "Customer", "LIABILITY",
                "CUSTOMER", customerId, "USD");
        setId(account, accountId);

        when(balances.findByWalletId(walletId)).thenReturn(Optional.of(balance));
        when(accounts.findByOwnerIdAndCurrencyCode(customerId, "USD"))
                .thenReturn(Optional.of(account));
        when(lines.calculateNetBalance(accountId, "USD"))
                .thenReturn(new BigDecimal("90.00"));

        assertThrows(IllegalStateException.class,
                () -> new LedgerInvariantService(lines, accounts, balances)
                        .verifyWalletBalance(customerId, walletId, "USD"));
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
}
