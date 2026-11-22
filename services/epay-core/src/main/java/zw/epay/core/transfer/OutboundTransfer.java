package zw.epay.core.transfer;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "outbound_transfers", schema = "epay_payment")
public class OutboundTransfer {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(name = "transfer_reference", nullable = false, unique = true) private String transferReference;
    @Column(name = "customer_id", nullable = false) private UUID customerId;
    @Column(name = "wallet_id", nullable = false) private UUID walletId;
    @Column(name = "hold_id") private UUID holdId;
    @Column(name = "rail_code", nullable = false) private String railCode;
    @Column(name = "bank_code", nullable = false) private String bankCode;
    @Column(name = "account_number", nullable = false) private String accountNumber;
    @Column(name = "account_name", nullable = false) private String accountName;
    @Column(nullable = false, precision = 20, scale = 6) private BigDecimal amount;
    @Column(name = "fee_amount", nullable = false, precision = 20, scale = 6) private BigDecimal feeAmount;
    @Column(name = "tax_amount", nullable = false, precision = 20, scale = 6) private BigDecimal taxAmount;
    @Column(name = "total_amount", nullable = false, precision = 20, scale = 6) private BigDecimal totalAmount;
    @Column(name = "currency_code", nullable = false) private String currencyCode;
    @Column private String reference;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private TransferStatus status;
    @Column(name = "risk_level") private String riskLevel;
    @Column(name = "otp_challenge_id") private UUID otpChallengeId;
    @Column(name = "rail_reference") private String railReference;
    @Column(name = "failure_code") private String failureCode;
    @Column(name = "ledger_transaction_id") private UUID ledgerTransactionId;
    @Column(name = "idempotency_key", nullable = false) private String idempotencyKey;
    @Column(name = "submit_attempts", nullable = false) private int submitAttempts;
    @Column(name = "query_attempts", nullable = false) private int queryAttempts;
    @Column(name = "next_check_at") private OffsetDateTime nextCheckAt;
    @Column(name = "unknown_since") private OffsetDateTime unknownSince;
    @Column(name = "needs_reconciliation", nullable = false) private boolean needsReconciliation;
    @Column(name = "expires_at") private OffsetDateTime expiresAt;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;
    @Column(name = "updated_at", nullable = false) private OffsetDateTime updatedAt;
    @Column(name = "completed_at") private OffsetDateTime completedAt;

    protected OutboundTransfer() {}

    public OutboundTransfer(String transferReference, UUID customerId, UUID walletId, String railCode, String bankCode,
                            String accountNumber, String accountName, BigDecimal amount, BigDecimal feeAmount,
                            BigDecimal taxAmount, String currencyCode, String reference, String idempotencyKey,
                            String riskLevel) {
        this.transferReference = transferReference;
        this.customerId = customerId;
        this.walletId = walletId;
        this.railCode = railCode;
        this.bankCode = bankCode;
        this.accountNumber = accountNumber;
        this.accountName = accountName;
        this.amount = amount;
        this.feeAmount = feeAmount;
        this.taxAmount = taxAmount;
        this.totalAmount = amount.add(feeAmount).add(taxAmount);
        this.currencyCode = currencyCode;
        this.reference = reference;
        this.idempotencyKey = idempotencyKey;
        this.riskLevel = riskLevel;
        this.status = TransferStatus.CREATED;
    }

    @PrePersist void prePersist() { createdAt = updatedAt = OffsetDateTime.now(ZoneOffset.UTC); }
    @PreUpdate void preUpdate() { updatedAt = OffsetDateTime.now(ZoneOffset.UTC); }

    /** Applies a state change; illegal transitions are refused. Returns the previous status. */
    public TransferStatus moveTo(TransferStatus next, OffsetDateTime now) {
        if (!status.canMoveTo(next)) {
            throw new IllegalStateException("INVALID_TRANSFER_STATE_TRANSITION");
        }
        TransferStatus previous = status;
        status = next;
        if (next == TransferStatus.UNKNOWN && unknownSince == null) unknownSince = now;
        if (next.isTerminal()) {
            completedAt = now;
            nextCheckAt = null;
            expiresAt = null;
        }
        return previous;
    }

    public void attachHold(UUID holdId) { this.holdId = holdId; }
    public void requireAction(UUID challengeId, OffsetDateTime expiresAt) { this.otpChallengeId = challengeId; this.expiresAt = expiresAt; }
    public void recordSubmit(String railReference, OffsetDateTime nextCheck) {
        submitAttempts++;
        if (railReference != null) this.railReference = railReference;
        this.nextCheckAt = nextCheck;
    }
    public void railReference(String reference) { if (reference != null) this.railReference = reference; }
    public void recordQuery(OffsetDateTime nextCheck) { queryAttempts++; this.nextCheckAt = nextCheck; }
    public void scheduleCheck(OffsetDateTime nextCheck) { this.nextCheckAt = nextCheck; }
    public void fail(String code) { this.failureCode = code; }
    public void succeeded(UUID ledgerTransactionId) { this.ledgerTransactionId = ledgerTransactionId; }
    public void flagForReconciliation() { this.needsReconciliation = true; }

    public UUID getId() { return id; }
    public String getTransferReference() { return transferReference; }
    public UUID getCustomerId() { return customerId; }
    public UUID getWalletId() { return walletId; }
    public UUID getHoldId() { return holdId; }
    public String getRailCode() { return railCode; }
    public String getBankCode() { return bankCode; }
    public String getAccountNumber() { return accountNumber; }
    public String getAccountName() { return accountName; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getFeeAmount() { return feeAmount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public String getReference() { return reference; }
    public TransferStatus getStatus() { return status; }
    public String getRiskLevel() { return riskLevel; }
    public UUID getOtpChallengeId() { return otpChallengeId; }
    public String getRailReference() { return railReference; }
    public String getFailureCode() { return failureCode; }
    public UUID getLedgerTransactionId() { return ledgerTransactionId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public int getSubmitAttempts() { return submitAttempts; }
    public int getQueryAttempts() { return queryAttempts; }
    public OffsetDateTime getNextCheckAt() { return nextCheckAt; }
    public OffsetDateTime getUnknownSince() { return unknownSince; }
    public boolean isNeedsReconciliation() { return needsReconciliation; }
    public OffsetDateTime getExpiresAt() { return expiresAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getCompletedAt() { return completedAt; }
}
