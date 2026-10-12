package zw.epay.core.service;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import zw.epay.core.api.QrVoucherCreateRequest;
import zw.epay.core.domain.Customer;
import zw.epay.core.domain.IdentityUser;
import zw.epay.core.domain.QrVoucher;
import zw.epay.core.repository.*;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class QrVoucherServiceTest {

    @Test
    void idempotentReplayVerifiesPinAndDoesNotDebitOrPostAgain() throws Exception {
        var vouchers = mock(QrVoucherRepository.class);
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var passwords = mock(PasswordEncoder.class);

        UUID userId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        var user = mock(IdentityUser.class);
        when(user.getId()).thenReturn(userId);
        when(users.findByUserNumber("CUS-1")).thenReturn(Optional.of(user));
        var customer = new Customer(userId, "CUS-1", "Test", null, "Customer", "ZWE", "ZWE");
        setId(customer, customerId);
        when(customers.findByUserId(userId)).thenReturn(Optional.of(customer));

        var existing = new QrVoucher("VCH-EXISTING", customerId, new BigDecimal("25.00"), "USD",
                "encoded-password", "epay://voucher/VCH-EXISTING", OffsetDateTime.now().plusMinutes(20), "idem-1");
        when(vouchers.findByCreatorCustomerIdAndIdempotencyKey(customerId, "idem-1"))
                .thenReturn(Optional.of(existing));
        when(passwords.matches("voucher-secret", "encoded-password")).thenReturn(true);

        var service = new QrVoucherService(vouchers, users, customers, wallets, balances, accounts, ledger, pins, passwords);
        var response = service.create("CUS-1", "idem-1",
                new QrVoucherCreateRequest(new BigDecimal("25.00"), "USD", "voucher-secret", "1234", 60));

        assertEquals("VCH-EXISTING", response.voucherReference());
        assertEquals("ACTIVE", response.status());
        verify(vouchers).lockIdempotencyKey(customerId + ":idem-1");
        verify(pins).verify(userId, "1234");
        verify(vouchers).findByCreatorCustomerIdAndIdempotencyKey(customerId, "idem-1");
        verifyNoInteractions(wallets, balances, accounts, ledger);
        verify(vouchers, never()).save(any(QrVoucher.class));
    }

    @Test
    void invalidPinPreventsReturningExistingVoucher() throws Exception {
        var vouchers = mock(QrVoucherRepository.class);
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var passwords = mock(PasswordEncoder.class);

        UUID userId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        var user = mock(IdentityUser.class);
        when(user.getId()).thenReturn(userId);
        when(users.findByUserNumber("CUS-1")).thenReturn(Optional.of(user));
        var customer = new Customer(userId, "CUS-1", "Test", null, "Customer", "ZWE", "ZWE");
        setId(customer, customerId);
        when(customers.findByUserId(userId)).thenReturn(Optional.of(customer));
        doThrow(new IllegalArgumentException("INVALID_TRANSACTION_PIN")).when(pins).verify(userId, "0000");

        var service = new QrVoucherService(vouchers, users, customers, wallets, balances, accounts, ledger, pins, passwords);
        var error = assertThrows(IllegalArgumentException.class, () -> service.create("CUS-1", "idem-2",
                new QrVoucherCreateRequest(new BigDecimal("25.00"), "USD", "voucher-secret", "0000", 60)));

        assertEquals("INVALID_TRANSACTION_PIN", error.getMessage());
        verify(vouchers).lockIdempotencyKey(customerId + ":idem-2");
        verify(vouchers, never()).findByCreatorCustomerIdAndIdempotencyKey(any(), anyString());
        verifyNoInteractions(wallets, balances, accounts, ledger);
    }

    @Test
    void rejectsIdempotencyReplayWhenVoucherPasswordDiffers() throws Exception {
        var vouchers = mock(QrVoucherRepository.class);
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var passwords = mock(PasswordEncoder.class);

        UUID userId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        var user = mock(IdentityUser.class);
        when(user.getId()).thenReturn(userId);
        when(users.findByUserNumber("CUS-1")).thenReturn(Optional.of(user));
        var customer = new Customer(userId, "CUS-1", "Test", null, "Customer", "ZWE", "ZWE");
        setId(customer, customerId);
        when(customers.findByUserId(userId)).thenReturn(Optional.of(customer));
        when(vouchers.findByCreatorCustomerIdAndIdempotencyKey(customerId, "idem-3"))
                .thenReturn(Optional.of(new QrVoucher("VCH-EXISTING", customerId, new BigDecimal("25.00"), "USD",
                        "encoded-password", "epay://voucher/VCH-EXISTING", OffsetDateTime.now().plusMinutes(20), "idem-3")));
        when(passwords.matches("different-secret", "encoded-password")).thenReturn(false);

        var service = new QrVoucherService(vouchers, users, customers, wallets, balances, accounts, ledger, pins, passwords);
        var error = assertThrows(IllegalArgumentException.class, () -> service.create("CUS-1", "idem-3",
                new QrVoucherCreateRequest(new BigDecimal("25.00"), "USD", "different-secret", "1234", 60)));

        assertEquals("IDEMPOTENCY_KEY_REUSED", error.getMessage());
        verify(pins).verify(userId, "1234");
        verifyNoInteractions(wallets, balances, accounts, ledger);
    }

    private static void setId(Object entity, UUID id) throws Exception {
        Field field = entity.getClass().getDeclaredField("id");
        field.setAccessible(true);
        field.set(entity, id);
    }
}
