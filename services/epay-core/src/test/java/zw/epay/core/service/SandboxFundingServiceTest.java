package zw.epay.core.service;

import org.junit.jupiter.api.Test;
import zw.epay.core.api.FundingRequest;
import zw.epay.core.domain.*;
import zw.epay.core.repository.*;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SandboxFundingServiceTest {

    @Test
    void repeatedFundingIdempotencyKeyDoesNotCreateSecondFunding() {
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var fundings = mock(SandboxFundingRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var transactions = mock(LedgerTransactionRepository.class);
        var events = mock(FinancialEventService.class);

        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();

        var wallet = new Wallet("WLT-100", customerId, "USD");
        setId(wallet, walletId);

        var funding = new SandboxFunding(
                "FND-EXISTING", customerId, walletId,
                new BigDecimal("500.00"), "USD", "fund-1", transactionId);

        var tx = new LedgerTransaction("TX-EXISTING", "FUNDING", "test");
        setId(tx, transactionId);

        when(wallets.findByOwnerIdAndCurrencyCode(customerId, "USD"))
                .thenReturn(Optional.of(wallet));
        when(balances.findByWalletIdForUpdate(walletId))
                .thenReturn(Optional.of(new WalletBalance(walletId)));
        when(fundings.findByCustomerIdAndIdempotencyKey(customerId, "fund-1"))
                .thenReturn(Optional.of(funding));
        when(transactions.findById(transactionId)).thenReturn(Optional.of(tx));

        var service = new SandboxFundingService(wallets, balances, accounts, fundings,
                ledger, transactions, events, mock(LedgerInvariantService.class));

        var response = service.fund(customerId,
                new FundingRequest(new BigDecimal("500.00"), "USD", "test"), "fund-1");

        assertEquals("FND-EXISTING", response.fundingNumber());
        verify(ledger, never()).post(anyString(), anyString(), anyString(), anyString(),
                any(UUID.class), any(UUID.class), any(BigDecimal.class), anyString());
        verify(fundings, never()).save(any());
    }

    @Test
    void reusedFundingKeyWithDifferentAmountIsRejected() {
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var fundings = mock(SandboxFundingRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var transactions = mock(LedgerTransactionRepository.class);
        var events = mock(FinancialEventService.class);

        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();

        var wallet = new Wallet("WLT-101", customerId, "USD");
        setId(wallet, walletId);
        var balance = new WalletBalance(walletId);

        var funding = new SandboxFunding(
                "FND-EXISTING", customerId, walletId,
                new BigDecimal("500.00"), "USD", "fund-2", transactionId);

        when(wallets.findByOwnerIdAndCurrencyCode(customerId, "USD"))
                .thenReturn(Optional.of(wallet));
        when(balances.findByWalletIdForUpdate(walletId))
                .thenReturn(Optional.of(balance));
        when(fundings.findByCustomerIdAndIdempotencyKey(customerId, "fund-2"))
                .thenReturn(Optional.of(funding));

        var service = new SandboxFundingService(wallets, balances, accounts, fundings,
                ledger, transactions, events, mock(LedgerInvariantService.class));

        assertThrows(IllegalArgumentException.class,
                () -> service.fund(customerId,
                        new FundingRequest(new BigDecimal("600.00"), "USD", "test"), "fund-2"));

        verify(ledger, never()).post(anyString(), anyString(), anyString(), anyString(),
                any(UUID.class), any(UUID.class), any(BigDecimal.class), anyString());
    }

    private static void setId(Wallet wallet, UUID id) {
        try {
            var field = Wallet.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(wallet, id);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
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
}
