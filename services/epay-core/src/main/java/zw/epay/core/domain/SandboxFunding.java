package zw.epay.core.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "sandbox_fundings", schema = "epay_ledger")
public class SandboxFunding {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "funding_number", nullable = false, unique = true)
    private String fundingNumber;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;

    @Column(nullable = false, precision = 20, scale = 6)
    private BigDecimal amount;

    @Column(name = "currency_code", nullable = false)
    private String currencyCode;

    @Column(name = "idempotency_key", nullable = false)
    private String idempotencyKey;

    @Column(name = "transaction_id", nullable = false)
    private UUID transactionId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected SandboxFunding() {}

    public SandboxFunding(String fundingNumber, UUID customerId, UUID walletId,
                          BigDecimal amount, String currencyCode, String idempotencyKey,
                          UUID transactionId) {
        this.fundingNumber = fundingNumber;
        this.customerId = customerId;
        this.walletId = walletId;
        this.amount = amount;
        this.currencyCode = currencyCode;
        this.idempotencyKey = idempotencyKey;
        this.transactionId = transactionId;
    }

    @PrePersist
    void prePersist() {
        createdAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
    }

    public UUID getId() { return id; }
    public String getFundingNumber() { return fundingNumber; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrencyCode() { return currencyCode; }
    public UUID getTransactionId() { return transactionId; }
}
