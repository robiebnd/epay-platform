package zw.epay.core.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "vouchers", schema = "epay_voucher")
public class QrVoucher {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "voucher_reference", nullable = false, unique = true)
    private String voucherReference;
    @Column(name = "creator_customer_id", nullable = false)
    private UUID creatorCustomerId;
    @Column(name = "claimed_by_customer_id")
    private UUID claimedByCustomerId;
    @Column(name = "idempotency_key")
    private String idempotencyKey;
    @Column(nullable = false, precision = 20, scale = 6)
    private BigDecimal amount;
    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;
    @Column(nullable = false)
    private String status;
    @Column(name = "failed_password_attempts", nullable = false)
    private int failedPasswordAttempts;
    @Column(name = "qr_payload", nullable = false)
    private String qrPayload;
    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;
    @Column(name = "claimed_at")
    private OffsetDateTime claimedAt;
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected QrVoucher() {}

    public QrVoucher(String reference, UUID creatorCustomerId, BigDecimal amount, String currencyCode,
                     String passwordHash, String qrPayload, OffsetDateTime expiresAt, String idempotencyKey) {
        this.voucherReference = reference;
        this.creatorCustomerId = creatorCustomerId;
        this.amount = amount;
        this.currencyCode = currencyCode;
        this.passwordHash = passwordHash;
        this.qrPayload = qrPayload;
        this.expiresAt = expiresAt;
        this.idempotencyKey = idempotencyKey;
        this.status = "ACTIVE";
        this.failedPasswordAttempts = 0;
    }

    @PrePersist void onCreate() {
        OffsetDateTime now = OffsetDateTime.now(java.time.ZoneOffset.UTC);
        createdAt = now;
        updatedAt = now;
    }
    @PreUpdate void onUpdate() { updatedAt = OffsetDateTime.now(java.time.ZoneOffset.UTC); }

    public void failedPasswordAttempt() {
        failedPasswordAttempts++;
        if (failedPasswordAttempts >= 5) status = "LOCKED";
    }
    public void markExpired() { status = "EXPIRED"; }
    public void markCancelled() { status = "CANCELLED"; }
    public void claim(UUID customerId) {
        if (!"ACTIVE".equals(status)) throw new IllegalStateException("VOUCHER_NOT_ACTIVE");
        if (creatorCustomerId.equals(customerId)) throw new IllegalArgumentException("VOUCHER_CREATOR_CANNOT_CLAIM");
        claimedByCustomerId = customerId;
        claimedAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
        status = "CLAIMED";
    }
    public UUID getId() { return id; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getVoucherReference() { return voucherReference; }
    public UUID getCreatorCustomerId() { return creatorCustomerId; }
    public UUID getClaimedByCustomerId() { return claimedByCustomerId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrencyCode() { return currencyCode; }
    public String getPasswordHash() { return passwordHash; }
    public String getStatus() { return status; }
    public int getFailedPasswordAttempts() { return failedPasswordAttempts; }
    public String getQrPayload() { return qrPayload; }
    public OffsetDateTime getExpiresAt() { return expiresAt; }
    public OffsetDateTime getClaimedAt() { return claimedAt; }
}