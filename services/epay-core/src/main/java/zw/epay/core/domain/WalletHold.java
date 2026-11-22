package zw.epay.core.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/** Funds reserved on a wallet for one in-flight operation. */
@Entity
@Table(name = "wallet_holds", schema = "epay_wallet")
public class WalletHold {
    public static final String ACTIVE = "ACTIVE", CAPTURED = "CAPTURED", RELEASED = "RELEASED", EXPIRED = "EXPIRED";

    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(name = "hold_reference", nullable = false, unique = true) private String holdReference;
    @Column(name = "wallet_id", nullable = false) private UUID walletId;
    @Column(nullable = false, precision = 20, scale = 6) private BigDecimal amount;
    @Column(name = "currency_code", nullable = false) private String currencyCode;
    @Column(nullable = false) private String reason;
    @Column(name = "resource_reference", nullable = false) private String resourceReference;
    @Column(nullable = false) private String status;
    @Column(name = "auto_expire", nullable = false) private boolean autoExpire;
    @Column(name = "expires_at") private OffsetDateTime expiresAt;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;
    @Column(name = "closed_at") private OffsetDateTime closedAt;

    protected WalletHold() {}

    public WalletHold(String holdReference, UUID walletId, BigDecimal amount, String currencyCode, String reason,
                      String resourceReference, boolean autoExpire, OffsetDateTime expiresAt) {
        if (autoExpire && expiresAt == null) throw new IllegalArgumentException("HOLD_EXPIRY_REQUIRED");
        this.holdReference = holdReference;
        this.walletId = walletId;
        this.amount = amount;
        this.currencyCode = currencyCode;
        this.reason = reason;
        this.resourceReference = resourceReference;
        this.autoExpire = autoExpire;
        this.expiresAt = expiresAt;
        this.status = ACTIVE;
    }

    @PrePersist void prePersist() { createdAt = OffsetDateTime.now(ZoneOffset.UTC); }

    public void close(String finalStatus) {
        if (!ACTIVE.equals(status)) throw new IllegalStateException("HOLD_NOT_ACTIVE");
        if (!CAPTURED.equals(finalStatus) && !RELEASED.equals(finalStatus) && !EXPIRED.equals(finalStatus))
            throw new IllegalArgumentException("INVALID_HOLD_STATUS");
        status = finalStatus;
        closedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public UUID getId() { return id; }
    public String getHoldReference() { return holdReference; }
    public UUID getWalletId() { return walletId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrencyCode() { return currencyCode; }
    public String getReason() { return reason; }
    public String getResourceReference() { return resourceReference; }
    public String getStatus() { return status; }
    public boolean isAutoExpire() { return autoExpire; }
    public OffsetDateTime getExpiresAt() { return expiresAt; }
}
