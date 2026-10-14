package zw.epay.core.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "withdrawal_requests", schema = "epay_cashout")
public class WithdrawalRequest {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "withdrawal_reference", nullable = false, unique = true)
    private String withdrawalReference;
    @Column(name = "customer_id", nullable = false)
    private UUID customerId;
    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;
    @Column(nullable = false, precision = 20, scale = 6)
    private BigDecimal amount;
    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;
    @Column(nullable = false, length = 30)
    private String status;
    @Column(name = "qr_payload", nullable = false, length = 160)
    private String qrPayload;
    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;
    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;
    @Column(name = "completed_at")
    private OffsetDateTime completedAt;
    @Column(name = "cancelled_at")
    private OffsetDateTime cancelledAt;
    @Column(name = "completed_by_agent_id")
    private UUID completedByAgentId;
    @Column(name = "assigned_agent_id")
    private UUID assignedAgentId;

    protected WithdrawalRequest() {}

    public WithdrawalRequest(String reference, UUID customerId, UUID walletId, BigDecimal amount,
            String currencyCode, String idempotencyKey, OffsetDateTime expiresAt, UUID assignedAgentId) {
        this.withdrawalReference = reference;
        this.customerId = customerId;
        this.walletId = walletId;
        this.amount = amount;
        this.currencyCode = currencyCode;
        this.idempotencyKey = idempotencyKey;
        this.assignedAgentId = assignedAgentId;
        this.expiresAt = expiresAt;
        this.qrPayload = "epay://withdrawal/" + reference;
        this.status = "PENDING_AGENT";
    }

    @PrePersist
    void onCreate() { if (createdAt == null) createdAt = OffsetDateTime.now(ZoneOffset.UTC); }

    public void cancel() {
        if (!"PENDING_AGENT".equals(status)) throw new IllegalStateException("WITHDRAWAL_NOT_PENDING");
        status = "CANCELLED";
        cancelledAt = OffsetDateTime.now(ZoneOffset.UTC);
    }
    public void complete(UUID agentId) {
        if (!"PENDING_AGENT".equals(status)) throw new IllegalStateException("WITHDRAWAL_NOT_PENDING");
        if (expiresAt == null || !expiresAt.isAfter(OffsetDateTime.now(ZoneOffset.UTC))) throw new IllegalStateException("WITHDRAWAL_EXPIRED");
        status = "COMPLETED";
        completedAt = OffsetDateTime.now(ZoneOffset.UTC);
        completedByAgentId = agentId;
    }
    public void expire() {
        if (!"PENDING_AGENT".equals(status)) throw new IllegalStateException("WITHDRAWAL_NOT_PENDING");
        status = "EXPIRED";
    }
    public UUID getId() { return id; }
    public String getWithdrawalReference() { return withdrawalReference; }
    public UUID getCustomerId() { return customerId; }
    public UUID getWalletId() { return walletId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrencyCode() { return currencyCode; }
    public String getStatus() { return status; }
    public String getQrPayload() { return qrPayload; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getExpiresAt() { return expiresAt; }
    public OffsetDateTime getCompletedAt() { return completedAt; }
    public UUID getCompletedByAgentId() { return completedByAgentId; }
    public UUID getAssignedAgentId() { return assignedAgentId; }
}
