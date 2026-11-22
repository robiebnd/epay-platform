package zw.epay.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import zw.epay.core.domain.CheckoutSession;
import zw.epay.core.domain.Customer;
import zw.epay.core.domain.LedgerAccount;
import zw.epay.core.domain.Payment;
import zw.epay.core.domain.Wallet;
import zw.epay.core.domain.WalletBalance;
import zw.epay.core.repository.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PaymentOrchestratorTest {

    private CheckoutSessionRepository sessions;
    private PaymentEventRepository events;
    private PaymentRepository payments;
    private RiskService risk;
    private LedgerPostingService ledger;
    private LedgerAccountRepository accounts;
    private FinancialEventService financialEvents;
    private WalletLookupRepository wallets;
    private WalletBalanceRepository balances;
    private LedgerInvariantService invariants;
    private CustomerRepository customers;
    private TransactionPinService pins;
    private PaymentOrchestrator orchestrator;

    private final UUID customerId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID merchantId = UUID.randomUUID();
    private final UUID walletId = UUID.randomUUID();
    private final UUID customerAccountId = UUID.randomUUID();
    private final UUID merchantAccountId = UUID.randomUUID();
    private final UUID feeAccountId = UUID.randomUUID();
    private final UUID taxAccountId = UUID.randomUUID();
    private WalletBalance balance;

    @BeforeEach
    void setUp() {
        sessions = mock(CheckoutSessionRepository.class);
        events = mock(PaymentEventRepository.class);
        payments = mock(PaymentRepository.class);
        risk = mock(RiskService.class);
        ledger = mock(LedgerPostingService.class);
        accounts = mock(LedgerAccountRepository.class);
        financialEvents = mock(FinancialEventService.class);
        wallets = mock(WalletLookupRepository.class);
        balances = mock(WalletBalanceRepository.class);
        invariants = mock(LedgerInvariantService.class);
        customers = mock(CustomerRepository.class);
        pins = mock(TransactionPinService.class);
        orchestrator = new PaymentOrchestrator(sessions, events, payments, risk, ledger, accounts,
                financialEvents, wallets, balances, invariants, customers, pins, new ObjectMapper());

        Customer customer = mock(Customer.class);
        when(customer.getUserId()).thenReturn(userId);
        when(customers.findById(customerId)).thenReturn(Optional.of(customer));

        Wallet wallet = new Wallet("WLT-CUST", customerId, "USD");
        setField(Wallet.class, wallet, "id", walletId);
        when(wallets.findByOwnerIdAndCurrencyCode(customerId, "USD")).thenReturn(Optional.of(wallet));

        balance = new WalletBalance(walletId);
        when(balances.findByWalletIdForUpdate(walletId)).thenReturn(Optional.of(balance));

        // Build account mocks before stubbing the repository (nested stubbing is not allowed).
        LedgerAccount customerAccount = account(customerAccountId);
        LedgerAccount merchantAccount = account(merchantAccountId);
        LedgerAccount feeAccount = account(feeAccountId);
        LedgerAccount taxAccount = account(taxAccountId);
        when(accounts.findByOwnerIdAndCurrencyCode(customerId, "USD")).thenReturn(Optional.of(customerAccount));
        when(accounts.findByOwnerIdAndCurrencyCode(merchantId, "USD")).thenReturn(Optional.of(merchantAccount));
        when(accounts.findByAccountNumber("EPAY-FEE-USD")).thenReturn(Optional.of(feeAccount));
        when(accounts.findByAccountNumber("EPAY-TAX-USD")).thenReturn(Optional.of(taxAccount));

        when(risk.evaluate(any(), any(), any(), anyString()))
                .thenReturn(new RiskService.RiskDecision("LOW", 0, "NORMAL", null));
        when(ledger.postBalanced(anyString(), anyString(), anyString(), anyString(), anyList(), anyString()))
                .thenReturn(new LedgerPostingService.PostedJournal(UUID.randomUUID(), "TXN-1", UUID.randomUUID()));
        when(payments.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void paidCheckoutDebitsCustomerTotalAndPostsOneBalancedJournal() {
        CheckoutSession session = session(new BigDecimal("100.00"), new BigDecimal("1.00"),
                new BigDecimal("0.15"), null);
        balance.credit(new BigDecimal("150.00"));

        var response = orchestrator.authorize("CHK-1", customerId, "1234");

        assertEquals("COMPLETED", response.status());
        assertEquals(0, new BigDecimal("48.85").compareTo(balance.getAvailableBalance()),
                "customer must be debited amount + fee + tax");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<LedgerPostingService.PostingLine>> lines = ArgumentCaptor.forClass(List.class);
        verify(ledger).postBalanced(eq("GATEWAY_PAYMENT"), eq("CHK-1"), anyString(), eq("PAYMENT"),
                lines.capture(), eq("USD"));
        var posted = lines.getValue();
        assertLine(posted, customerAccountId, "DEBIT", "101.15");
        assertLine(posted, merchantAccountId, "CREDIT", "100.00");
        assertLine(posted, feeAccountId, "CREDIT", "1.00");
        assertLine(posted, taxAccountId, "CREDIT", "0.15");
        BigDecimal debits = posted.stream().filter(l -> l.direction().equals("DEBIT"))
                .map(LedgerPostingService.PostingLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credits = posted.stream().filter(l -> l.direction().equals("CREDIT"))
                .map(LedgerPostingService.PostingLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, debits.compareTo(credits));

        verify(pins).verify(userId, "1234");
        verify(invariants).verifyWalletBalance(customerId, walletId, "USD");
        assertEquals("COMPLETED", session.getStatus());
    }

    @Test
    void insufficientFundsPostsNothing() {
        session(new BigDecimal("100.00"), BigDecimal.ZERO, BigDecimal.ZERO, null);
        balance.credit(new BigDecimal("99.99"));

        var error = assertThrows(IllegalStateException.class,
                () -> orchestrator.authorize("CHK-1", customerId, "1234"));

        assertEquals("INSUFFICIENT_FUNDS", error.getMessage());
        verifyNoInteractions(ledger);
        assertEquals(0, new BigDecimal("99.99").compareTo(balance.getAvailableBalance()));
    }

    @Test
    void expiredCheckoutIsMarkedAndNotCharged() {
        CheckoutSession session = session(new BigDecimal("10.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        balance.credit(new BigDecimal("50.00"));

        var error = assertThrows(PaymentOrchestrator.PaymentDeclinedException.class,
                () -> orchestrator.authorize("CHK-1", customerId, "1234"));

        assertEquals("CHECKOUT_EXPIRED", error.getMessage());
        assertEquals("EXPIRED", session.getStatus());
        verifyNoInteractions(ledger, pins);
    }

    @Test
    void rejectedPinPostsNothing() {
        session(new BigDecimal("10.00"), BigDecimal.ZERO, BigDecimal.ZERO, null);
        balance.credit(new BigDecimal("50.00"));
        doThrow(new IllegalArgumentException("INVALID_TRANSACTION_PIN")).when(pins).verify(userId, "0000");

        assertThrows(IllegalArgumentException.class, () -> orchestrator.authorize("CHK-1", customerId, "0000"));

        verifyNoInteractions(ledger);
        assertEquals(0, new BigDecimal("50.00").compareTo(balance.getAvailableBalance()));
    }

    @Test
    void highRiskIsDeclinedWithoutDebit() {
        CheckoutSession session = session(new BigDecimal("10.00"), BigDecimal.ZERO, BigDecimal.ZERO, null);
        balance.credit(new BigDecimal("50.00"));
        when(risk.evaluate(any(), any(), any(), anyString()))
                .thenReturn(new RiskService.RiskDecision("HIGH", 90, "TEST", UUID.randomUUID()));

        assertThrows(PaymentOrchestrator.PaymentDeclinedException.class,
                () -> orchestrator.authorize("CHK-1", customerId, "1234"));

        assertEquals("FAILED", session.getStatus());
        verifyNoInteractions(ledger);
    }

    @Test
    void alreadyPaidCheckoutReturnsExistingResultWithoutSecondCharge() {
        CheckoutSession session = session(new BigDecimal("10.00"), BigDecimal.ZERO, BigDecimal.ZERO, null);
        session.markCustomer(customerId);
        session.markCaptured(UUID.randomUUID(), "LOW", "WALLET_POSTED");

        var response = orchestrator.authorize("CHK-1", customerId, null);

        assertEquals("COMPLETED", response.status());
        verifyNoInteractions(ledger, pins);
    }

    @Test
    void checkoutPaidByAnotherCustomerCannotBeReplayed() {
        CheckoutSession session = session(new BigDecimal("10.00"), BigDecimal.ZERO, BigDecimal.ZERO, null);
        session.markCustomer(UUID.randomUUID());
        session.markCaptured(UUID.randomUUID(), "LOW", "WALLET_POSTED");

        var error = assertThrows(IllegalStateException.class,
                () -> orchestrator.authorize("CHK-1", customerId, "1234"));
        assertEquals("CHECKOUT_ALREADY_PAID", error.getMessage());
    }

    private CheckoutSession session(BigDecimal amount, BigDecimal fee, BigDecimal tax, OffsetDateTime expires) {
        CheckoutSession s = new CheckoutSession("CHK-1", merchantId, amount, "USD", fee, tax, "idem",
                null, null, null, expires);
        setField(CheckoutSession.class, s, "id", UUID.randomUUID());
        when(sessions.findByCheckoutReference("CHK-1")).thenReturn(Optional.of(s));
        return s;
    }

    private static LedgerAccount account(UUID id) {
        LedgerAccount account = mock(LedgerAccount.class);
        when(account.getId()).thenReturn(id);
        return account;
    }

    private static void assertLine(List<LedgerPostingService.PostingLine> lines, UUID account,
                                   String direction, String amount) {
        assertTrue(lines.stream().anyMatch(l -> l.accountId().equals(account)
                        && l.direction().equals(direction)
                        && l.amount().compareTo(new BigDecimal(amount)) == 0),
                "missing " + direction + " " + amount + " on " + account);
    }

    private static <T> void setField(Class<T> type, T target, String name, Object value) {
        try {
            var field = type.getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
