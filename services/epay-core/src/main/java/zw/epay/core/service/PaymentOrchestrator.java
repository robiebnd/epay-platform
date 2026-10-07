package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.*;
import zw.epay.core.domain.*;
import zw.epay.core.repository.*;

import java.util.UUID;

@Service
public class PaymentOrchestrator {

    private final CheckoutSessionRepository sessions;
    private final PaymentEventRepository events;
    private final PaymentRepository payments;
    private final RiskService risk;
    private final PaymentRail rail;
    private final LedgerPostingService ledger;
    private final LedgerAccountRepository accounts;
    private final FinancialEventService financialEvents;

    public PaymentOrchestrator(
            CheckoutSessionRepository sessions,
            PaymentEventRepository events,
            PaymentRepository payments,
            RiskService risk,
            PaymentRail rail,
            LedgerPostingService ledger,
            LedgerAccountRepository accounts,
            FinancialEventService financialEvents) {
        this.sessions = sessions;
        this.events = events;
        this.payments = payments;
        this.risk = risk;
        this.rail = rail;
        this.ledger = ledger;
        this.accounts = accounts;
        this.financialEvents = financialEvents;
    }

    @Transactional
    public CheckoutPaymentResponse authorize(String reference, UUID customerId) {
        var s = sessions.findByCheckoutReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("CHECKOUT_NOT_FOUND"));

        if (customerId == null) {
            throw new IllegalArgumentException("CUSTOMER_REQUIRED");
        }

        if ("COMPLETED".equals(s.getStatus())) {
            var existing = s.getPaymentId() == null
                    ? null
                    : payments.findById(s.getPaymentId()).orElse(null);
            return response(
                    s,
                    "COMPLETED",
                    s.getRiskStatus(),
                    "CAPTURED",
                    existing == null ? null : existing.getPaymentNumber());
        }

        if ("FAILED".equals(s.getStatus())) {
            throw new IllegalStateException("CHECKOUT_NOT_PAYABLE");
        }

        payments.lockIdempotencyKey(customerId + ":" + s.getCheckoutReference());

        var idem = payments.findByPayerIdAndIdempotencyKey(
                customerId,
                s.getIdempotencyKey());

        if (idem.isPresent() && Payment.COMPLETED.equals(idem.get().getStatus())) {
            s.markCustomer(customerId);
            s.markCaptured(
                    idem.get().getId(),
                    s.getRiskStatus(),
                    "CAPTURED");
            sessions.save(s);

            return response(
                    s,
                    "COMPLETED",
                    s.getRiskStatus(),
                    "CAPTURED",
                    idem.get().getPaymentNumber());
        }

        s.markCustomer(customerId);

        var decision = risk.evaluate(
                customerId,
                null,
                s.getAmount(),
                s.getCurrencyCode());

        if ("HIGH".equals(decision.level())) {
            s.markFailed("HIGH", "NOT_ATTEMPTED");
            sessions.save(s);
            throw new IllegalStateException("PAYMENT_REQUIRES_REVIEW");
        }

        var rr = rail.authorize(new PaymentRail.RailRequest(
                s.getId(),
                s.getTotalAmount(),
                s.getCurrencyCode(),
                s.getCheckoutReference()));

        if (!"AUTHORIZED".equals(rr.status())) {
            s.markFailed(decision.level(), rr.status());
            sessions.save(s);
            throw new IllegalStateException("PAYMENT_RAIL_DECLINED");
        }

        var captured = rail.capture(rr.externalId());

        if (!"CAPTURED".equals(captured.status())) {
            s.markFailed(decision.level(), captured.status());
            sessions.save(s);
            throw new IllegalStateException("PAYMENT_CAPTURE_FAILED");
        }

        var merchantAccount = accounts
                .findByOwnerIdAndCurrencyCode(s.getMerchantId(), s.getCurrencyCode())
                .orElseThrow(() -> new IllegalStateException("MERCHANT_LEDGER_ACCOUNT_NOT_FOUND"));

        var gatewayAccount = accounts
                .findByAccountNumber("EPAY-GATEWAY-" + s.getCurrencyCode())
                .orElseThrow(() -> new IllegalStateException("GATEWAY_LEDGER_ACCOUNT_NOT_FOUND"));

        var posted = ledger.post(
                "GATEWAY_PAYMENT",
                s.getCheckoutReference(),
                "Gateway payment capture",
                "PAYMENT",
                gatewayAccount.getId(),
                merchantAccount.getId(),
                s.getAmount(),
                s.getCurrencyCode());

        var payment = new Payment(
                "PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 18).toUpperCase(),
                posted.transactionId(),
                "CUSTOMER",
                customerId,
                "MERCHANT",
                s.getMerchantId(),
                s.getAmount(),
                s.getFeeAmount(),
                s.getTaxAmount(),
                s.getTotalAmount(),
                s.getCurrencyCode(),
                s.getIdempotencyKey(),
                s.getCheckoutReference());

        payment.transitionTo(Payment.PROCESSING);
        payment.transitionTo(Payment.COMPLETED);
        payment = payments.save(payment);

        s.markCaptured(
                payment.getId(),
                decision.level(),
                captured.status());
        sessions.save(s);

        var eventRef = "PEV-" + UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 18)
                .toUpperCase();

        String eventPayload = "{"
                + "\"checkoutReference\":\"" + s.getCheckoutReference() + "\","
                + "\"paymentNumber\":\"" + payment.getPaymentNumber() + "\","
                + "\"amount\":" + s.getAmount() + ","
                + "\"currency\":\"" + s.getCurrencyCode() + "\","
                + "\"railReference\":\"" + captured.externalId() + "\""
                + "}";

        events.save(new PaymentEvent(
                s.getId(),
                eventRef,
                "PAYMENT_CAPTURED",
                "PENDING",
                eventPayload));

        String financialEventPayload = "{"
                + "\"paymentNumber\":\"" + payment.getPaymentNumber() + "\","
                + "\"checkoutReference\":\"" + s.getCheckoutReference() + "\","
                + "\"amount\":" + s.getAmount() + ","
                + "\"currency\":\"" + s.getCurrencyCode() + "\""
                + "}";

        financialEvents.record(
                "PAYMENT_CAPTURED",
                "PAYMENT",
                payment.getId(),
                customerId,
                financialEventPayload);

        return response(
                s,
                "COMPLETED",
                decision.level(),
                captured.status(),
                payment.getPaymentNumber());
    }

    private CheckoutPaymentResponse response(
            CheckoutSession s,
            String status,
            String riskStatus,
            String railStatus,
            String paymentNumber) {
        return new CheckoutPaymentResponse(
                s.getCheckoutReference(),
                status,
                s.getAmount(),
                s.getFeeAmount(),
                s.getTaxAmount(),
                s.getTotalAmount(),
                s.getCurrencyCode(),
                riskStatus,
                railStatus,
                paymentNumber);
    }
}
