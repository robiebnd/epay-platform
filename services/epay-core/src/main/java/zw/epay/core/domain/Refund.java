package zw.epay.core.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="refunds", schema="epay_payment")
public class Refund {
    @Id @GeneratedValue(strategy=GenerationType.UUID)
    private UUID id;

    @Column(name="refund_number", nullable=false, unique=true)
    private String refundNumber;

    @Column(name="payment_id", nullable=false)
    private UUID paymentId;

    @Column(name="transaction_id", nullable=false)
    private UUID transactionId;

    @Column(name="initiator_id", nullable=false)
    private UUID initiatorId;

    @Column(nullable=false, precision=20, scale=6)
    private BigDecimal amount;

    @Column(name="currency_code", nullable=false, length=3)
    private String currencyCode;

    @Column(name="reason")
    private String reason;

    @Column(nullable=false)
    private String status;

    @Column(name="idempotency_key", nullable=false)
    private String idempotencyKey;

    @Column(name="created_at", nullable=false)
    private OffsetDateTime createdAt;

    @Column(name="completed_at")
    private OffsetDateTime completedAt;

    protected Refund() {}

    public Refund(String refundNumber, UUID paymentId, UUID transactionId, UUID initiatorId,
                  BigDecimal amount, String currencyCode, String reason,
                  String status, String idempotencyKey) {
        this.refundNumber = refundNumber;
        this.paymentId = paymentId;
        this.transactionId = transactionId;
        this.initiatorId = initiatorId;
        this.amount = amount;
        this.currencyCode = currencyCode;
        this.reason = reason;
        this.status = status;
    this.idempotencyKey = idempotencyKey;
    }

    @PrePersist
    void prePersist() {
        createdAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
        if ("COMPLETED".equals(status)) completedAt = createdAt;
    }

    public UUID getId(){ return id; }
    public String getRefundNumber(){ return refundNumber; }
    public UUID getPaymentId(){ return paymentId; }
    public UUID getTransactionId(){ return transactionId; }
    public BigDecimal getAmount(){ return amount; }
    public String getCurrencyCode(){ return currencyCode; }
    public String getStatus(){ return status; }
}
