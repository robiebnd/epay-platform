package zw.epay.core.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.CheckoutPaymentResponse;
import zw.epay.core.domain.CheckoutSession;
import zw.epay.core.domain.Payment;
import zw.epay.core.domain.PaymentEvent;
import zw.epay.core.domain.Wallet;
import zw.epay.core.domain.WalletBalance;
import zw.epay.core.repository.CheckoutSessionRepository;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.LedgerAccountRepository;
import zw.epay.core.repository.PaymentEventRepository;
import zw.epay.core.repository.PaymentRepository;
import zw.epay.core.repository.WalletBalanceRepository;
import zw.epay.core.repository.WalletLookupRepository;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pays a gateway checkout session from the customer's e-Pay wallet.
 *
 * <p>Money rules enforced here:
 * <ul>
 *   <li>The customer's wallet is debited the full total (amount + fee + tax) under a row lock,
 *       so concurrent payments cannot spend the same funds.</li>
 *   <li>One balanced journal posts the debit and the credits to the merchant, fee revenue and
 *       tax payable accounts. Nothing is credited unless the customer is debited.</li>
 *   <li>The customer authorises the debit with their transaction PIN.</li>
 *   <li>Declines and expiry are persisted (no money has moved at that point) and then reported.</li>
 * </ul>
 */
@Service
public class PaymentOrchestrator {

    private static final String WALLET_RAIL_POSTED = "WALLET_POSTED";

    private final CheckoutSessionRepository sessions;
    private final PaymentEventRepository events;
    private final PaymentRepository payments;
    private final RiskService risk;
    private final LedgerPostingService ledger;
    private final LedgerAccountRepository accounts;
    private final FinancialEventService financialEvents;
    private final WalletLookupRepository wallets;
    private final WalletBalanceRepository balances;
    private final LedgerInvariantService ledgerInvariants;
    private final CustomerRepository customers;
    private final TransactionPinService pins;
    private final ObjectMapper json;

    public PaymentOrchestrator(
            CheckoutSessionRepository sessions,
            PaymentEventRepository events,
            PaymentRepository payments,
            RiskService risk,
            LedgerPostingService ledger,
            LedgerAccountRepository accounts,
            FinancialEventService financialEvents,
            WalletLookupRepository wallets,
            WalletBalanceRepository balances,
            LedgerInvariantService ledgerInvariants,
            CustomerRepository customers,
            TransactionPinService pins,
            ObjectMapper json) {
        this.sessions = sessions;
        this.events = events;
        this.payments = payments;
        this.risk = risk;
        this.ledger = ledger;
        this.accounts = accounts;
        this.financialEvents = financialEvents;
        this.wallets = wallets;
        this.balances = balances;
        this.ledgerInvariants = ledgerInvariants;
        this.customers = customers;
        this.pins = pins;
        this.json = json;
    }

    @Transactional(noRollbackFor = {PaymentDeclinedException.class, TransactionPinRejectedException.class})
    public CheckoutPaymentResponse authorize(String reference, UUID customerId, String transactionPin) {
        if (customerId == null) {
            throw new IllegalArgumentException("CUSTOMER_REQUIRED");
        }
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("CHECKOUT_REFERENCE_REQUIRED");
        }
        // Serialise all attempts on this checkout before reading its state, so a double-tap or a
        // retried request cannot pay twice.
        payments.lockIdempotencyKey("checkout:" + reference);
        CheckoutSession s = sessions.findByCheckoutReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("CHECKOUT_NOT_FOUND"));

        if ("COMPLETED".equals(s.getStatus())) {
            if (s.getCustomerId() != null && !s.getCustomerId().equals(customerId)) {
                throw new IllegalStateException("CHECKOUT_ALREADY_PAID");
            }
            String paymentNumber = s.getPaymentId() == null ? null
                    : payments.findById(s.getPaymentId()).map(Payment::getPaymentNumber).orElse(null);
            return response(s, "COMPLETED", s.getRiskStatus(), s.getRailStatus(), paymentNumber);
        }
        if (!"CREATED".equals(s.getStatus())) {
            throw new IllegalStateException("CHECKOUT_NOT_PAYABLE");
        }
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (s.getExpiresAt() != null && !now.isBefore(s.getExpiresAt())) {
            s.markExpired();
            sessions.save(s);
            throw new PaymentDeclinedException("CHECKOUT_EXPIRED");
        }

        // Strong customer authentication before any debit.
        UUID userId = customers.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"))
                .getUserId();
        pins.verify(userId, transactionPin);

        String currency = s.getCurrencyCode();
        var decision = risk.evaluate(customerId, null, s.getTotalAmount(), currency);
        if ("HIGH".equals(decision.level())) {
            s.markCustomer(customerId);
            s.markFailed("HIGH", "NOT_ATTEMPTED");
            sessions.save(s);
            throw new PaymentDeclinedException("PAYMENT_REQUIRES_REVIEW");
        }

        Wallet wallet = wallets.findByOwnerIdAndCurrencyCode(customerId, currency)
                .orElseThrow(() -> new IllegalArgumentException("SOURCE_WALLET_NOT_FOUND"));
        WalletBalance balance = balances.findByWalletIdForUpdate(wallet.getId())
                .orElseThrow(() -> new IllegalStateException("SOURCE_BALANCE_NOT_FOUND"));
        if (balance.getAvailableBalance().compareTo(s.getTotalAmount()) < 0) {
            throw new IllegalStateException("INSUFFICIENT_FUNDS");
        }

        UUID customerAccount = accounts.findByOwnerIdAndCurrencyCode(customerId, currency)
                .orElseThrow(() -> new IllegalStateException("SOURCE_LEDGER_ACCOUNT_NOT_FOUND")).getId();
        UUID merchantAccount = accounts.findByOwnerIdAndCurrencyCode(s.getMerchantId(), currency)
                .orElseThrow(() -> new IllegalStateException("MERCHANT_LEDGER_ACCOUNT_NOT_FOUND")).getId();

        List<LedgerPostingService.PostingLine> lines = new ArrayList<>();
        lines.add(new LedgerPostingService.PostingLine(customerAccount, "DEBIT", s.getTotalAmount()));
        lines.add(new LedgerPostingService.PostingLine(merchantAccount, "CREDIT", s.getAmount()));
        if (s.getFeeAmount().signum() > 0) {
            UUID fee = accounts.findByAccountNumber("EPAY-FEE-" + currency)
                    .orElseThrow(() -> new IllegalStateException("FEE_LEDGER_ACCOUNT_NOT_FOUND")).getId();
            lines.add(new LedgerPostingService.PostingLine(fee, "CREDIT", s.getFeeAmount()));
        }
        if (s.getTaxAmount().signum() > 0) {
            UUID tax = accounts.findByAccountNumber("EPAY-TAX-" + currency)
                    .orElseThrow(() -> new IllegalStateException("TAX_LEDGER_ACCOUNT_NOT_FOUND")).getId();
            lines.add(new LedgerPostingService.PostingLine(tax, "CREDIT", s.getTaxAmount()));
        }

        balance.debit(s.getTotalAmount());
        var posted = ledger.postBalanced(
                "GATEWAY_PAYMENT",
                s.getCheckoutReference(),
                "Gateway checkout paid from e-Pay wallet",
                "PAYMENT",
                lines,
                currency);
        ledgerInvariants.verifyWalletBalance(customerId, wallet.getId(), currency);

        Payment payment = new Payment(
                "PAY-" + token(),
                posted.transactionId(),
                "CUSTOMER",
                customerId,
                "MERCHANT",
                s.getMerchantId(),
                s.getAmount(),
                s.getFeeAmount(),
                s.getTaxAmount(),
                s.getTotalAmount(),
                currency,
                "checkout:" + s.getCheckoutReference(),
                s.getCheckoutReference());
        payment.transitionTo(Payment.PROCESSING);
        payment.transitionTo(Payment.COMPLETED);
        payment = payments.save(payment);

        s.markCustomer(customerId);
        s.markCaptured(payment.getId(), decision.level(), WALLET_RAIL_POSTED);
        sessions.save(s);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("checkoutReference", s.getCheckoutReference());
        payload.put("paymentNumber", payment.getPaymentNumber());
        payload.put("transactionNumber", posted.transactionNumber());
        payload.put("amount", s.getAmount().toPlainString());
        payload.put("fee", s.getFeeAmount().toPlainString());
        payload.put("tax", s.getTaxAmount().toPlainString());
        payload.put("total", s.getTotalAmount().toPlainString());
        payload.put("currency", currency);
        String body = toJson(payload);

        events.save(new PaymentEvent(s.getId(), "PEV-" + token(), "PAYMENT_CAPTURED", "PENDING", body));
        financialEvents.record("PAYMENT_CAPTURED", "PAYMENT", payment.getId(), customerId, body);

        return response(s, "COMPLETED", decision.level(), WALLET_RAIL_POSTED, payment.getPaymentNumber());
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return json.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("EVENT_SERIALIZATION_FAILED", e);
        }
    }

    private static String token() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 18).toUpperCase();
    }

    private CheckoutPaymentResponse response(CheckoutSession s, String status, String riskStatus,
                                             String railStatus, String paymentNumber) {
        return new CheckoutPaymentResponse(
                s.getCheckoutReference(), status, s.getAmount(), s.getFeeAmount(), s.getTaxAmount(),
                s.getTotalAmount(), s.getCurrencyCode(), riskStatus, railStatus, paymentNumber);
    }

    /** A business decline. The transaction is committed (state is recorded) but no money moves. */
    public static class PaymentDeclinedException extends IllegalStateException {
        public PaymentDeclinedException(String code) {
            super(code);
        }
    }
}
