package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.RefundRequest;
import zw.epay.core.api.RefundResponse;
import zw.epay.core.domain.Payment;
import zw.epay.core.domain.Refund;
import zw.epay.core.repository.LedgerAccountRepository;
import zw.epay.core.repository.LedgerTransactionRepository;
import zw.epay.core.repository.PaymentRepository;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.MerchantRepository;
import zw.epay.core.repository.RefundRepository;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class RefundService {
    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final LedgerAccountRepository accounts;
    private final LedgerPostingService ledger;
    private final LedgerTransactionRepository transactions;
    private final FinancialEventService events;
    private final TransactionPinService pinService;
    private final CustomerRepository customers;
    private final MerchantRepository merchants;

    public RefundService(
            PaymentRepository payments,
            RefundRepository refunds,
            LedgerAccountRepository accounts,
            LedgerPostingService ledger,
            LedgerTransactionRepository transactions,
            FinancialEventService events,
            TransactionPinService pinService,
            CustomerRepository customers) {
        this(payments, refunds, accounts, ledger, transactions, events, pinService, customers, null);
    }

    @Autowired
    public RefundService(
            PaymentRepository payments,
            RefundRepository refunds,
            LedgerAccountRepository accounts,
            LedgerPostingService ledger,
            LedgerTransactionRepository transactions,
            FinancialEventService events,
            TransactionPinService pinService,
            CustomerRepository customers,
            MerchantRepository merchants) {
        this.payments = payments;
        this.refunds = refunds;
        this.accounts = accounts;
        this.ledger = ledger;
        this.transactions = transactions;
        this.events = events;
        this.pinService = pinService;
        this.customers = customers;
        this.merchants = merchants;
    }

    @Transactional(noRollbackFor = TransactionPinRejectedException.class)
    public RefundResponse refund(UUID initiatorId, String paymentNumber, RefundRequest request, String idempotencyKey, String transactionPin) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("IDEMPOTENCY_KEY_REQUIRED");
        }
        if (request == null || request.amount() == null || request.amount().signum() <= 0) {
            throw new IllegalArgumentException("INVALID_AMOUNT");
        }
        if (!"USD".equals(request.currencyCode())) {
            throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
        }

        var customer = customers.findById(initiatorId)
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
        pinService.verify(customer.getUserId(), transactionPin);

        Payment payment = payments.findByPaymentNumberForUpdate(paymentNumber)
                .orElseThrow(() -> new IllegalArgumentException("PAYMENT_NOT_FOUND"));

        if (!"COMPLETED".equals(payment.getStatus()) && !Payment.PARTIALLY_REFUNDED.equals(payment.getStatus())) {
            throw new IllegalArgumentException("PAYMENT_NOT_REFUNDABLE");
        }
        boolean payerAuthorized = payment.getPayerId().equals(initiatorId);
        boolean merchantAuthorized = "MERCHANT".equals(payment.getPayeeType())
                && merchants != null && merchants.findById(payment.getPayeeId()).map(m -> initiatorId.equals(m.getCustomerId())).orElse(false);
        if (!payerAuthorized && !merchantAuthorized) {
            throw new IllegalArgumentException("REFUND_NOT_AUTHORIZED");
        }
        if (!payment.getCurrencyCode().equals(request.currencyCode())) {
            throw new IllegalArgumentException("CURRENCY_MISMATCH");
        }

        var existing = refunds.findByPaymentIdAndIdempotencyKey(payment.getId(), idempotencyKey);
        if (existing.isPresent()) {
            Refund refund = existing.get();
            var tx = transactions.findById(refund.getTransactionId())
                    .orElseThrow(() -> new IllegalStateException("REFUND_TRANSACTION_NOT_FOUND"));
            BigDecimal refunded = refunds.sumCompletedAmount(payment.getId());
            return response(refund, payment, tx.getTransactionNumber(), payment.getAmount().subtract(refunded));
        }

        BigDecimal alreadyRefunded = refunds.sumCompletedAmount(payment.getId());
        BigDecimal remaining = payment.getAmount().subtract(alreadyRefunded);
        if (request.amount().compareTo(remaining) > 0) {
            throw new IllegalArgumentException("REFUND_EXCEEDS_REMAINING_AMOUNT");
        }

        UUID payerAccount = accounts.findByOwnerIdAndCurrencyCode(payment.getPayerId(), payment.getCurrencyCode())
                .orElseThrow(() -> new IllegalArgumentException("PAYER_LEDGER_ACCOUNT_NOT_FOUND"))
                .getId();
        UUID payeeAccount = accounts.findByOwnerIdAndCurrencyCode(payment.getPayeeId(), payment.getCurrencyCode())
                .orElseThrow(() -> new IllegalArgumentException("PAYEE_LEDGER_ACCOUNT_NOT_FOUND"))
                .getId();

        String refundNumber = "REF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();

        var posted = ledger.post(
                "PAYMENT_REFUND",
                refundNumber,
                request.reason(),
                "REFUND",
                payeeAccount,
                payerAccount,
                request.amount(),
                payment.getCurrencyCode());

        Refund refund = refunds.save(new Refund(
                refundNumber,
                payment.getId(),
                posted.transactionId(),
                initiatorId,
                request.amount(),
                payment.getCurrencyCode(),
                request.reason(),
                "COMPLETED",
                idempotencyKey));

        BigDecimal remainingAfterRefund = remaining.subtract(request.amount());
        if (remainingAfterRefund.signum() == 0) {
            payment.transitionTo(Payment.REFUNDED);
        } else if (payment.getStatus().equals(Payment.COMPLETED)) {
            payment.transitionTo(Payment.PARTIALLY_REFUNDED);
        }
        payments.save(payment);

        events.record(
                "PAYMENT_REFUNDED",
                "REFUND",
                refund.getId(),
                initiatorId,
                "{\"refundNumber\":\"" + refund.getRefundNumber() +
                        "\",\"paymentNumber\":\"" + payment.getPaymentNumber() +
                        "\",\"transactionNumber\":\"" + posted.transactionNumber() +
                        "\",\"amount\":" + request.amount() +
                        ",\"currency\":\"" + payment.getCurrencyCode() + "\"}");

        return response(refund, payment, posted.transactionNumber(), remainingAfterRefund);
    }

    private RefundResponse response(
            Refund refund,
            Payment payment,
            String transactionNumber,
            BigDecimal remaining) {
        return new RefundResponse(
                refund.getRefundNumber(),
                payment.getPaymentNumber(),
                transactionNumber,
                refund.getStatus(),
                refund.getAmount(),
                refund.getCurrencyCode(),
                remaining);
    }
}
