package zw.epay.core.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import zw.epay.core.api.RefundRequest;
import zw.epay.core.domain.LedgerAccount;
import zw.epay.core.domain.LedgerTransaction;
import zw.epay.core.domain.Payment;
import zw.epay.core.domain.Refund;
import zw.epay.core.repository.*;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RefundServiceTest {
    private PaymentRepository payments;
    private RefundRepository refunds;
    private LedgerAccountRepository accounts;
    private LedgerPostingService ledger;
    private LedgerTransactionRepository transactions;
    private FinancialEventService events;
    private TransactionPinService pinService;
    private CustomerRepository customers;
    private RefundService service;

    private UUID payer;
    private UUID payee;
    private UUID paymentId;

    @BeforeEach
    void setUp() {
        payments = mock(PaymentRepository.class);
        refunds = mock(RefundRepository.class);
        accounts = mock(LedgerAccountRepository.class);
        ledger = mock(LedgerPostingService.class);
        transactions = mock(LedgerTransactionRepository.class);
        events = mock(FinancialEventService.class);
        pinService = mock(TransactionPinService.class);
        customers = mock(CustomerRepository.class);
        service = new RefundService(payments, refunds, accounts, ledger, transactions, events, pinService, customers);

        payer = UUID.randomUUID();
        payee = UUID.randomUUID();
        paymentId = UUID.randomUUID();
        var customer = new zw.epay.core.domain.Customer(payer, "EPY-TEST", "Test", null, "Payer", "ZWE", "ZWE");
        when(customers.findById(payer)).thenReturn(Optional.of(customer));
        doNothing().when(pinService).verify(eq(payer), anyString());
    }

    @Test
    void partialRefundCreatesReverseLedgerPostingAndLeavesRemainingAmount() {
        Payment payment = new Payment("PAY-123", UUID.randomUUID(), payer, payee,
                new BigDecimal("100.00"), "USD", "transfer-key", "order-1");
        payment.transitionTo(Payment.PENDING);
        payment.transitionTo(Payment.PROCESSING);
        payment.transitionTo(Payment.COMPLETED);
        setId(payment, paymentId);

        LedgerAccount payerAccount = new LedgerAccount("A-PAYER", "Payer", "LIABILITY", "CUSTOMER", payer, "USD");
        LedgerAccount payeeAccount = new LedgerAccount("A-PAYEE", "Payee", "LIABILITY", "CUSTOMER", payee, "USD");
        setId(payerAccount, UUID.randomUUID());
        setId(payeeAccount, UUID.randomUUID());

        when(payments.findByPaymentNumberForUpdate("PAY-123")).thenReturn(Optional.of(payment));
        when(refunds.findByPaymentIdAndIdempotencyKey(paymentId, "refund-1")).thenReturn(Optional.empty());
        when(refunds.sumCompletedAmount(paymentId)).thenReturn(new BigDecimal("0.00"));
        when(refunds.save(any(Refund.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(accounts.findByOwnerIdAndCurrencyCode(payer, "USD")).thenReturn(Optional.of(payerAccount));
        when(accounts.findByOwnerIdAndCurrencyCode(payee, "USD")).thenReturn(Optional.of(payeeAccount));

        UUID txId = UUID.randomUUID();
        when(ledger.post(eq("PAYMENT_REFUND"), anyString(), eq(null), eq("REFUND"),
                eq(payeeAccount.getId()), eq(payerAccount.getId()),
                eq(new BigDecimal("40.00")), eq("USD")))
                .thenReturn(new LedgerPostingService.PostedJournal(txId, "TXN-REF-1", UUID.randomUUID()));

        RefundResponseAssertions result = new RefundResponseAssertions(
                service.refund(payer, "PAY-123",
                        new RefundRequest(new BigDecimal("40.00"), "USD", null), "refund-1", "1234"));

        assertEquals("PAY-123", result.paymentNumber());
        assertEquals(new BigDecimal("40.00"), result.amount());
        assertEquals(new BigDecimal("60.00"), result.remaining());

        verify(ledger).post(eq("PAYMENT_REFUND"), anyString(), eq(null), eq("REFUND"),
                eq(payeeAccount.getId()), eq(payerAccount.getId()),
                eq(new BigDecimal("40.00")), eq("USD"));
        verify(events).record(eq("PAYMENT_REFUNDED"), eq("REFUND"), any(), eq(payer), anyString());
    }

    @Test
    void overRefundIsRejected() {
        Payment payment = new Payment("PAY-123", UUID.randomUUID(), payer, payee,
                new BigDecimal("100.00"), "USD", "transfer-key", "order-1");
        payment.transitionTo(Payment.PENDING);
        payment.transitionTo(Payment.PROCESSING);
        payment.transitionTo(Payment.COMPLETED);
        setId(payment, paymentId);

        when(payments.findByPaymentNumberForUpdate("PAY-123")).thenReturn(Optional.of(payment));
        when(refunds.findByPaymentIdAndIdempotencyKey(paymentId, "refund-1")).thenReturn(Optional.empty());
        when(refunds.sumCompletedAmount(paymentId)).thenReturn(new BigDecimal("80.00"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                service.refund(payer, "PAY-123",
                        new RefundRequest(new BigDecimal("30.00"), "USD", "too much"), "refund-1", "1234"));

        assertEquals("REFUND_EXCEEDS_REMAINING_AMOUNT", ex.getMessage());
        verifyNoInteractions(ledger);
    }

    @Test
    void onlyOriginalPayerCanRefundWalletPayment() {
        Payment payment = new Payment("PAY-123", UUID.randomUUID(), payer, payee,
                new BigDecimal("100.00"), "USD", "transfer-key", "order-1");
        payment.transitionTo(Payment.PENDING);
        payment.transitionTo(Payment.PROCESSING);
        payment.transitionTo(Payment.COMPLETED);
        setId(payment, paymentId);
        when(payments.findByPaymentNumberForUpdate("PAY-123")).thenReturn(Optional.of(payment));

        UUID unauthorized = UUID.randomUUID();
        var unauthorizedCustomer = new zw.epay.core.domain.Customer(unauthorized, "EPY-OTHER", "Other", null, "Customer", "ZWE", "ZWE");
        when(customers.findById(unauthorized)).thenReturn(Optional.of(unauthorizedCustomer));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                service.refund(unauthorized, "PAY-123",
                        new RefundRequest(new BigDecimal("10.00"), "USD", "test"), "refund-1", "1234"));

        assertEquals("REFUND_NOT_AUTHORIZED", ex.getMessage());
    }

    @Test
    void idempotentReplayDoesNotCreateAnotherLedgerPosting() {
        Payment payment = new Payment("PAY-123", UUID.randomUUID(), payer, payee,
                new BigDecimal("100.00"), "USD", "transfer-key", "order-1");
        payment.transitionTo(Payment.PENDING);
        payment.transitionTo(Payment.PROCESSING);
        payment.transitionTo(Payment.COMPLETED);
        setId(payment, paymentId);

        UUID refundTxId = UUID.randomUUID();
        Refund existing = new Refund("REF-123", paymentId, refundTxId, payer,
                new BigDecimal("25.00"), "USD", "duplicate", "COMPLETED", "refund-1");
        LedgerTransaction tx = new LedgerTransaction("TXN-REF-EXISTING", "PAYMENT_REFUND", "REF-123");

        when(payments.findByPaymentNumberForUpdate("PAY-123")).thenReturn(Optional.of(payment));
        when(refunds.findByPaymentIdAndIdempotencyKey(paymentId, "refund-1")).thenReturn(Optional.of(existing));
        when(transactions.findById(refundTxId)).thenReturn(Optional.of(tx));
        when(refunds.sumCompletedAmount(paymentId)).thenReturn(new BigDecimal("25.00"));

        var result = service.refund(payer, "PAY-123",
                new RefundRequest(new BigDecimal("25.00"), "USD", "duplicate"), "refund-1", "1234");

        assertEquals("REF-123", result.refundNumber());
        assertEquals("TXN-REF-EXISTING", result.transactionNumber());
        assertEquals(new BigDecimal("75.00"), result.remainingRefundableAmount());
        verifyNoInteractions(ledger);
        verifyNoInteractions(events);
    }

    private static void setId(Object target, UUID id) {
        try {
            var field = target.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(target, id);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private record RefundResponseAssertions(
            String refundNumber,
            String paymentNumber,
            BigDecimal amount,
            BigDecimal remaining) {
        RefundResponseAssertions(zw.epay.core.api.RefundResponse r) {
            this(r.refundNumber(), r.paymentNumber(), r.amount(), r.remainingRefundableAmount());
        }
    }
}
