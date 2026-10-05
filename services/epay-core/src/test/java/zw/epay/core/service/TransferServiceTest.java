package zw.epay.core.service;

import org.junit.jupiter.api.Test;
import zw.epay.core.api.TransferRequest;
import zw.epay.core.domain.*;
import zw.epay.core.repository.*;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TransferServiceTest {

    @Test
    void repeatedIdempotencyKeyReturnsExistingPaymentWithoutSecondPosting() {
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var payments = mock(PaymentRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var events = mock(FinancialEventService.class);
        var customers = mock(CustomerRepository.class);
        var pin = mock(TransactionPinService.class);
        var limits = mock(TransferLimitService.class);
        var ledgerInvariants = mock(LedgerInvariantService.class);

        UUID sender = UUID.randomUUID();
        UUID recipient = UUID.randomUUID();
        UUID recipientWalletId = UUID.randomUUID();

        var existing = new Payment("PAY-EXISTING", UUID.randomUUID(), sender, recipient,
                new BigDecimal("100.00"), "USD", "idem-1", "test");
        existing.transitionTo(Payment.PROCESSING);
        existing.transitionTo(Payment.COMPLETED);

        var destination = new Wallet("WLT-DEST", recipient, "USD");
        setId(destination, recipientWalletId);

        when(wallets.findByWalletNumber("WLT-DEST")).thenReturn(Optional.of(destination));
        when(payments.findByPayerIdAndIdempotencyKey(sender, "idem-1"))
                .thenReturn(Optional.of(existing));

        var service = new TransferService(wallets, balances, accounts, payments, ledger,
                events, customers, pin, limits, ledgerInvariants);

        var request = new TransferRequest("WLT-DEST", new BigDecimal("100.00"), "USD", "test");

        var response = service.transfer(sender, request, "idem-1", "123456");

        assertEquals("PAY-EXISTING", response.paymentNumber());
        assertEquals("EXISTING", response.transactionNumber());
        verify(ledger, never()).post(anyString(), anyString(), anyString(), anyString(),
                any(UUID.class), any(UUID.class), any(BigDecimal.class), anyString());
        verify(pin, never()).verify(any(), anyString());
    }

    @Test
    void reusedIdempotencyKeyWithDifferentAmountIsRejected() {
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var payments = mock(PaymentRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var events = mock(FinancialEventService.class);
        var customers = mock(CustomerRepository.class);
        var pin = mock(TransactionPinService.class);
        var limits = mock(TransferLimitService.class);
        var ledgerInvariants = mock(LedgerInvariantService.class);

        UUID sender = UUID.randomUUID();
        UUID recipient = UUID.randomUUID();

        var existing = new Payment("PAY-EXISTING", UUID.randomUUID(), sender, recipient,
                new BigDecimal("100.00"), "USD", "idem-2", "test");
        existing.transitionTo(Payment.PROCESSING);
        existing.transitionTo(Payment.COMPLETED);

        var destination = new Wallet("WLT-DEST", recipient, "USD");

        when(wallets.findByWalletNumber("WLT-DEST")).thenReturn(Optional.of(destination));
        when(payments.findByPayerIdAndIdempotencyKey(sender, "idem-2"))
                .thenReturn(Optional.of(existing));

        var service = new TransferService(wallets, balances, accounts, payments, ledger,
                events, customers, pin, limits, ledgerInvariants);

        var request = new TransferRequest("WLT-DEST", new BigDecimal("125.00"), "USD", "test");

        assertThrows(IllegalArgumentException.class,
                () -> service.transfer(sender, request, "idem-2", "123456"));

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
}
