package zw.epay.core.service;

import org.junit.jupiter.api.Test;
import zw.epay.core.api.WithdrawalCreateRequest;
import zw.epay.core.domain.Customer;
import zw.epay.core.domain.WithdrawalRequest;
import zw.epay.core.domain.Wallet;
import zw.epay.core.repository.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WithdrawalServiceTest {

    @Test
    void rejectsAmountsOutsideConfiguredSandboxBoundsBeforeAccessingWallet() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins, mock(CashoutAgentRepository.class));

        assertThrows(IllegalArgumentException.class, () -> service.create("USR-1", "idem-1",
                new WithdrawalCreateRequest(new BigDecimal("0.99"), "USD", "1234")));
        assertThrows(IllegalArgumentException.class, () -> service.create("USR-1", "idem-2",
                new WithdrawalCreateRequest(new BigDecimal("1000.01"), "USD", "1234")));
        assertThrows(IllegalArgumentException.class, () -> service.create("USR-1", "idem-3",
                new WithdrawalCreateRequest(new BigDecimal("1.001"), "USD", "1234")));

        verifyNoInteractions(users, customers, wallets, balances, accounts, withdrawals, ledger, pins);
    }

    @Test
    void idempotentReplayVerifiesPinAndDoesNotPostOrReserveFundsAgain() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);

        UUID userId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        var user = mock(zw.epay.core.domain.IdentityUser.class);
        when(user.getId()).thenReturn(userId);
        when(users.findByUserNumber("USR-1")).thenReturn(Optional.of(user));
        var customer = new Customer(userId, "CUS-1", "Test", null, "Customer", "ZWE", "ZWE");
        setId(customer, customerId);
        when(customers.findByUserId(userId)).thenReturn(Optional.of(customer));
        var wallet = new Wallet("WLT-1", customerId, "USD");
        setId(wallet, walletId);
        when(wallets.findByOwnerIdAndCurrencyCode(customerId, "USD")).thenReturn(Optional.of(wallet));
        when(balances.findByWalletIdForUpdate(walletId)).thenReturn(Optional.of(mock(zw.epay.core.domain.WalletBalance.class)));

        var existing = new WithdrawalRequest("WDR-EXISTING", customerId, walletId,
                new BigDecimal("25.00"), "USD", "idem-1", OffsetDateTime.now().plusMinutes(20));
        when(withdrawals.findByCustomerIdAndIdempotencyKey(customerId, "idem-1")).thenReturn(Optional.of(existing));

        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins);
        var response = service.create("USR-1", "idem-1",
                new WithdrawalCreateRequest(new BigDecimal("25.00"), "USD", "1234"));

        assertEquals("WDR-EXISTING", response.withdrawalReference());
        assertEquals("PENDING_AGENT", response.status());
        verify(pins).verify(userId, "1234");
        verify(withdrawals).lockIdempotencyKey(customerId + ":idem-1");
        verify(ledger, never()).postBalanced(anyString(), anyString(), anyString(), anyString(), anyList(), anyString());
        verify(withdrawals, never()).save(any(WithdrawalRequest.class));
    }

    @Test
    void rejectsReusedIdempotencyKeyWithDifferentAmount() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);

        UUID userId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        var user = mock(zw.epay.core.domain.IdentityUser.class);
        when(user.getId()).thenReturn(userId);
        when(users.findByUserNumber("USR-1")).thenReturn(Optional.of(user));
        var customer = new Customer(userId, "CUS-1", "Test", null, "Customer", "ZWE", "ZWE");
        setId(customer, customerId);
        when(customers.findByUserId(userId)).thenReturn(Optional.of(customer));
        var wallet = new Wallet("WLT-1", customerId, "USD");
        setId(wallet, walletId);
        when(wallets.findByOwnerIdAndCurrencyCode(customerId, "USD")).thenReturn(Optional.of(wallet));
        when(balances.findByWalletIdForUpdate(walletId)).thenReturn(Optional.of(mock(zw.epay.core.domain.WalletBalance.class)));
        when(withdrawals.findByCustomerIdAndIdempotencyKey(customerId, "idem-2")).thenReturn(Optional.of(
                new WithdrawalRequest("WDR-EXISTING", customerId, walletId, new BigDecimal("25.00"), "USD",
                        "idem-2", OffsetDateTime.now().plusMinutes(20))));

        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins);
        assertThrows(IllegalArgumentException.class, () -> service.create("USR-1", "idem-2",
                new WithdrawalCreateRequest(new BigDecimal("30.00"), "USD", "1234")));
        verify(ledger, never()).postBalanced(anyString(), anyString(), anyString(), anyString(), anyList(), anyString());
    }

    private static void setId(Object entity, UUID id) {
        try {
            var field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
