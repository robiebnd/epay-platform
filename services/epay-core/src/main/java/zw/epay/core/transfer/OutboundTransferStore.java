package zw.epay.core.transfer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.Wallet;
import zw.epay.core.domain.WalletHold;
import zw.epay.core.rails.OutboundRail;
import zw.epay.core.repository.LedgerAccountRepository;
import zw.epay.core.repository.PaymentRepository;
import zw.epay.core.repository.WalletLookupRepository;
import zw.epay.core.service.FeeService;
import zw.epay.core.service.FinancialEventService;
import zw.epay.core.service.LedgerInvariantService;
import zw.epay.core.service.LedgerPostingService;
import zw.epay.core.service.OtpRejectedException;
import zw.epay.core.service.OtpService;
import zw.epay.core.service.PaymentOrchestrator.PaymentDeclinedException;
import zw.epay.core.service.RiskService;
import zw.epay.core.service.TransactionPinRejectedException;
import zw.epay.core.service.TransactionPinService;
import zw.epay.core.wallet.HoldService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Every database state change of an outbound transfer, each in one transaction. The external rail
 * call happens between these transactions (in {@link OutboundTransferService}), never inside one.
 * Each method locks the transfer row and re-checks its status, so retries, duplicate rail answers
 * and concurrent workers are all harmless.
 */
@Service
public class OutboundTransferStore {

    private static final Logger log = LoggerFactory.getLogger(OutboundTransferStore.class);

    static final String OTP_PURPOSE = "TRANSFER_CONFIRM";
    static final Duration ACTION_TTL = Duration.ofMinutes(10);
    static final Duration SUBMIT_LEASE = Duration.ofMinutes(2);
    static final Duration RECONCILIATION_THRESHOLD = Duration.ofMinutes(15);

    private final OutboundTransferRepository transfers;
    private final OutboundTransferEventRepository history;
    private final PaymentRepository locks;
    private final WalletLookupRepository wallets;
    private final LedgerAccountRepository accounts;
    private final LedgerPostingService ledger;
    private final LedgerInvariantService invariants;
    private final HoldService holds;
    private final FeeService fees;
    private final RiskService risk;
    private final TransactionPinService pins;
    private final OtpService otp;
    private final FinancialEventService events;
    private final ObjectMapper json;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired
    public OutboundTransferStore(OutboundTransferRepository transfers, OutboundTransferEventRepository history,
                                 PaymentRepository locks, WalletLookupRepository wallets,
                                 LedgerAccountRepository accounts, LedgerPostingService ledger,
                                 LedgerInvariantService invariants, HoldService holds, FeeService fees,
                                 RiskService risk, TransactionPinService pins, OtpService otp,
                                 FinancialEventService events, ObjectMapper json) {
        this(transfers, history, locks, wallets, accounts, ledger, invariants, holds, fees, risk, pins, otp, events,
                json, Clock.systemUTC());
    }

    OutboundTransferStore(OutboundTransferRepository transfers, OutboundTransferEventRepository history,
                          PaymentRepository locks, WalletLookupRepository wallets, LedgerAccountRepository accounts,
                          LedgerPostingService ledger, LedgerInvariantService invariants, HoldService holds,
                          FeeService fees, RiskService risk, TransactionPinService pins, OtpService otp,
                          FinancialEventService events, ObjectMapper json, Clock clock) {
        this.transfers = transfers;
        this.history = history;
        this.locks = locks;
        this.wallets = wallets;
        this.accounts = accounts;
        this.ledger = ledger;
        this.invariants = invariants;
        this.holds = holds;
        this.fees = fees;
        this.risk = risk;
        this.pins = pins;
        this.otp = otp;
        this.events = events;
        this.json = json.copy();
        this.clock = clock;
    }

    public record NewTransfer(BigDecimal amount, String currencyCode, String bankCode, String accountNumber,
                              String accountName, String reference) {}

    /**
     * Opens a transfer: idempotency, PIN, risk, fee, funds hold. Ends in PROCESSING (ready to send)
     * or REQUIRES_ACTION (step-up code sent). PIN failures and risk declines commit their records.
     */
    @Transactional(noRollbackFor = {TransactionPinRejectedException.class, PaymentDeclinedException.class})
    public OutboundTransfer open(UUID customerId, UUID userId, String userNumber, NewTransfer r, String idempotencyKey,
                                 String transactionPin, OutboundRail rail) {
        locks.lockIdempotencyKey("bank-transfer:" + customerId + ":" + idempotencyKey);
        var existing = transfers.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
        if (existing.isPresent()) {
            OutboundTransfer t = existing.get();
            if (t.getAmount().compareTo(r.amount()) != 0 || !t.getCurrencyCode().equals(r.currencyCode())
                    || !t.getBankCode().equals(r.bankCode()) || !t.getAccountNumber().equals(r.accountNumber())) {
                throw new IllegalArgumentException("IDEMPOTENCY_KEY_REUSED");
            }
            return t;
        }

        pins.verify(userId, transactionPin);

        var caps = rail.capabilities();
        if (!caps.currencies().contains(r.currencyCode())) throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
        if (r.amount().compareTo(caps.maxAmount()) > 0) throw new IllegalArgumentException("AMOUNT_ABOVE_RAIL_LIMIT");

        var quote = fees.quote(r.amount(), r.currencyCode(), "BANK_TRANSFER", "EPAY_WALLET");
        BigDecimal total = quote.total();
        var decision = risk.evaluate(customerId, null, total, r.currencyCode());
        if ("HIGH".equals(decision.level())) {
            throw new PaymentDeclinedException("PAYMENT_REQUIRES_REVIEW");
        }

        Wallet wallet = wallets.findByOwnerIdAndCurrencyCode(customerId, r.currencyCode())
                .orElseThrow(() -> new IllegalArgumentException("SOURCE_WALLET_NOT_FOUND"));
        String reference = "BTR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 18).toUpperCase();
        OutboundTransfer t = transfers.save(new OutboundTransfer(reference, customerId, wallet.getId(), rail.code(),
                r.bankCode(), r.accountNumber(), r.accountName(), quote.amount(), quote.fee(), quote.tax(),
                r.currencyCode(), r.reference(), idempotencyKey, decision.level()));
        record(t, null, TransferStatus.CREATED, "risk=" + decision.level());

        WalletHold hold = holds.place(wallet.getId(), t.getTotalAmount(), t.getCurrencyCode(), "BANK_TRANSFER",
                t.getTransferReference(), false, null);
        t.attachHold(hold.getId());

        OffsetDateTime now = now();
        if ("MEDIUM".equals(decision.level())) {
            UUID challenge = otp.start(userNumber, OTP_PURPOSE);
            t.requireAction(challenge, now.plus(ACTION_TTL));
            move(t, TransferStatus.REQUIRES_ACTION, "step-up code sent");
        } else {
            move(t, TransferStatus.PROCESSING, "ready to send");
            t.scheduleCheck(now.plus(SUBMIT_LEASE));
        }
        return transfers.save(t);
    }

    /** Completes step-up. A wrong code commits the failed attempt; an expired transfer is expired. */
    @Transactional(noRollbackFor = {OtpRejectedException.class, PaymentDeclinedException.class})
    public OutboundTransfer confirm(UUID customerId, String userNumber, String transferReference, UUID challengeId,
                                    String code) {
        OutboundTransfer t = lockOwned(customerId, transferReference);
        if (t.getStatus() != TransferStatus.REQUIRES_ACTION) throw new IllegalStateException("TRANSFER_NOT_AWAITING_ACTION");
        if (t.getExpiresAt() != null && !now().isBefore(t.getExpiresAt())) {
            expireLocked(t);
            throw new PaymentDeclinedException("TRANSFER_EXPIRED");
        }
        if (challengeId == null || !challengeId.equals(t.getOtpChallengeId())) throw new OtpRejectedException("OTP_NOT_VALID");
        otp.verifyForPurpose(userNumber, challengeId, code, OTP_PURPOSE);
        move(t, TransferStatus.PROCESSING, "step-up verified");
        t.scheduleCheck(now().plus(SUBMIT_LEASE));
        return transfers.save(t);
    }

    @Transactional
    public OutboundTransfer cancel(UUID customerId, String transferReference) {
        OutboundTransfer t = lockOwned(customerId, transferReference);
        if (t.getStatus() != TransferStatus.REQUIRES_ACTION) throw new IllegalStateException("TRANSFER_CANNOT_BE_CANCELLED");
        releaseHold(t, false);
        move(t, TransferStatus.CANCELLED, "cancelled by customer");
        return transfers.save(t);
    }

    /**
     * Leases a PROCESSING transfer for sending and returns the rail instruction, or null if it is not
     * in a sendable state. Committed before the rail is called.
     */
    @Transactional
    public OutboundRail.Instruction leaseForSubmit(UUID transferId) {
        OutboundTransfer t = transfers.lockSkip(transferId).orElse(null);
        if (t == null || t.getStatus() != TransferStatus.PROCESSING) return null;
        t.recordSubmit(null, now().plus(SUBMIT_LEASE));
        transfers.save(t);
        return new OutboundRail.Instruction(t.getTransferReference(), t.getAmount(), t.getCurrencyCode(),
                t.getBankCode(), t.getAccountNumber(), t.getAccountName(),
                t.getReference() == null ? "e-Pay transfer" : t.getReference());
    }

    /** Applies a rail answer. Idempotent: a transfer already in a terminal state is left unchanged. */
    @Transactional
    public OutboundTransfer apply(UUID transferId, OutboundRail.Result result, boolean fromQuery) {
        OutboundTransfer t = transfers.lock(transferId).orElseThrow(() -> new IllegalStateException("TRANSFER_NOT_FOUND"));
        if (t.getStatus().isTerminal()) return t;
        if (t.getStatus() != TransferStatus.PROCESSING && t.getStatus() != TransferStatus.UNKNOWN) return t;
        OffsetDateTime now = now();
        if (fromQuery) t.recordQuery(now.plus(backoff(t.getQueryAttempts())));
        t.railReference(result.railReference());

        switch (result.status()) {
            case SUCCEEDED -> settle(t);
            case FAILED -> {
                releaseHold(t, false);
                t.fail(result.failureCode() == null ? "RAIL_REJECTED" : result.failureCode());
                move(t, TransferStatus.FAILED, "rail: " + t.getFailureCode());
                notifyCustomer(t, "Bank transfer failed",
                        "Your transfer of " + t.getAmount().toPlainString() + " " + t.getCurrencyCode()
                                + " could not be completed. The funds are back in your wallet.");
            }
            case PENDING -> t.scheduleCheck(now.plus(backoff(t.getQueryAttempts())));
            case UNKNOWN -> {
                if (t.getStatus() == TransferStatus.PROCESSING) move(t, TransferStatus.UNKNOWN, "rail outcome unknown");
                t.scheduleCheck(now.plus(backoff(t.getQueryAttempts())));
                if (!t.isNeedsReconciliation() && t.getUnknownSince() != null
                        && Duration.between(t.getUnknownSince(), now).compareTo(RECONCILIATION_THRESHOLD) >= 0) {
                    t.flagForReconciliation();
                    log.error("Transfer {} has been UNKNOWN since {}; flagged for reconciliation. Funds stay on hold.",
                            t.getTransferReference(), t.getUnknownSince());
                }
            }
        }
        return transfers.save(t);
    }

    /** Expires a transfer whose step-up window passed. */
    @Transactional
    public boolean expire(UUID transferId) {
        OutboundTransfer t = transfers.lockSkip(transferId).orElse(null);
        if (t == null || t.getStatus() != TransferStatus.REQUIRES_ACTION
                || t.getExpiresAt() == null || now().isBefore(t.getExpiresAt())) return false;
        expireLocked(t);
        return true;
    }

    @Transactional(readOnly = true)
    public OutboundTransfer get(UUID customerId, String transferReference) {
        return transfers.findByTransferReference(transferReference)
                .filter(t -> t.getCustomerId().equals(customerId))
                .orElseThrow(() -> new IllegalArgumentException("TRANSFER_NOT_FOUND"));
    }

    @Transactional(readOnly = true)
    public List<OutboundTransferEvent> history(UUID transferId) {
        return history.findByTransferIdOrderByCreatedAtAsc(transferId);
    }

    private void settle(OutboundTransfer t) {
        holds.capture(t.getHoldId());
        String currency = t.getCurrencyCode();
        UUID customerAccount = accounts.findByOwnerIdAndCurrencyCode(t.getCustomerId(), currency)
                .orElseThrow(() -> new IllegalStateException("SOURCE_LEDGER_ACCOUNT_NOT_FOUND")).getId();
        UUID clearing = accounts.findByAccountNumber("EPAY-RAIL-" + t.getRailCode() + "-" + currency)
                .orElseThrow(() -> new IllegalStateException("RAIL_CLEARING_ACCOUNT_NOT_FOUND")).getId();
        List<LedgerPostingService.PostingLine> lines = new ArrayList<>();
        lines.add(new LedgerPostingService.PostingLine(customerAccount, "DEBIT", t.getTotalAmount()));
        lines.add(new LedgerPostingService.PostingLine(clearing, "CREDIT", t.getAmount()));
        if (t.getFeeAmount().signum() > 0) {
            lines.add(new LedgerPostingService.PostingLine(accounts.findByAccountNumber("EPAY-FEE-" + currency)
                    .orElseThrow(() -> new IllegalStateException("FEE_LEDGER_ACCOUNT_NOT_FOUND")).getId(),
                    "CREDIT", t.getFeeAmount()));
        }
        if (t.getTaxAmount().signum() > 0) {
            lines.add(new LedgerPostingService.PostingLine(accounts.findByAccountNumber("EPAY-TAX-" + currency)
                    .orElseThrow(() -> new IllegalStateException("TAX_LEDGER_ACCOUNT_NOT_FOUND")).getId(),
                    "CREDIT", t.getTaxAmount()));
        }
        var posted = ledger.postBalanced("BANK_TRANSFER_OUT", t.getTransferReference(),
                "Wallet to bank transfer via " + t.getRailCode(), "TRANSFER", lines, currency);
        invariants.verifyWalletBalance(t.getCustomerId(), t.getWalletId(), currency);
        t.succeeded(posted.transactionId());
        move(t, TransferStatus.SUCCEEDED, "rail confirmed");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("transferReference", t.getTransferReference());
        payload.put("transactionNumber", posted.transactionNumber());
        payload.put("amount", t.getAmount().toPlainString());
        payload.put("fee", t.getFeeAmount().toPlainString());
        payload.put("total", t.getTotalAmount().toPlainString());
        payload.put("currency", currency);
        payload.put("rail", t.getRailCode());
        events.record("BANK_TRANSFER_SUCCEEDED", "OUTBOUND_TRANSFER", t.getId(), t.getCustomerId(), write(payload));
        notifyCustomer(t, "Bank transfer sent", "Your transfer of " + t.getAmount().toPlainString() + " "
                + currency + " to account " + mask(t.getAccountNumber()) + " was completed.");
    }

    private void expireLocked(OutboundTransfer t) {
        releaseHold(t, true);
        move(t, TransferStatus.EXPIRED, "step-up not completed in time");
        transfers.save(t);
    }

    private void releaseHold(OutboundTransfer t, boolean expired) {
        if (t.getHoldId() != null) holds.release(t.getHoldId(), expired);
    }

    private OutboundTransfer lockOwned(UUID customerId, String transferReference) {
        OutboundTransfer found = transfers.findByTransferReference(transferReference)
                .filter(t -> t.getCustomerId().equals(customerId))
                .orElseThrow(() -> new IllegalArgumentException("TRANSFER_NOT_FOUND"));
        return transfers.lock(found.getId()).orElseThrow();
    }

    private void move(OutboundTransfer t, TransferStatus next, String detail) {
        TransferStatus previous = t.moveTo(next, now());
        record(t, previous, next, detail);
    }

    private void record(OutboundTransfer t, TransferStatus from, TransferStatus to, String detail) {
        history.save(new OutboundTransferEvent(t.getId(), from, to, detail));
    }

    private void notifyCustomer(OutboundTransfer t, String title, String message) {
        events.notifyCustomer(t.getCustomerId(), title, message, "TRANSACTION", "OUTBOUND_TRANSFER", t.getId());
    }

    static Duration backoff(int attempts) {
        long seconds = Math.min(3600, 30L << Math.min(attempts, 7));
        return Duration.ofSeconds(seconds);
    }

    static String mask(String account) {
        return account.length() <= 4 ? "****" : "****" + account.substring(account.length() - 4);
    }

    private String write(Map<String, Object> payload) {
        try {
            return json.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("EVENT_SERIALIZATION_FAILED", e);
        }
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }
}
