package zw.epay.core.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity @Table(name="payments",schema="epay_payment")
public class Payment {
    public static final String INITIATED = "INITIATED";
    public static final String REQUIRES_ACTION = "REQUIRES_ACTION";
    public static final String PENDING = "PENDING";
    public static final String PROCESSING = "PROCESSING";
    public static final String COMPLETED = "COMPLETED";
    public static final String FAILED = "FAILED";
    public static final String REVERSED = "REVERSED";
    public static final String REFUNDED = "REFUNDED";
    public static final String PARTIALLY_REFUNDED = "PARTIALLY_REFUNDED";
    public static final String CANCELLED = "CANCELLED";
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="payment_number",nullable=false,unique=true) private String paymentNumber;
    @Column(name="transaction_id",nullable=false) private UUID transactionId;
    @Column(name="payer_type",nullable=false) private String payerType;
    @Column(name="payer_id",nullable=false) private UUID payerId;
    @Column(name="payee_type",nullable=false) private String payeeType;
    @Column(name="payee_id",nullable=false) private UUID payeeId;
    @Column(nullable=false,precision=20,scale=6) private BigDecimal amount;
    @Column(name="currency_code",nullable=false,length=3) private String currencyCode;
    @Column(name="fee_amount",nullable=false,precision=20,scale=6) private BigDecimal feeAmount=BigDecimal.ZERO;
    @Column(name="tax_amount",nullable=false,precision=20,scale=6) private BigDecimal taxAmount=BigDecimal.ZERO;
    @Column(name="total_amount",nullable=false,precision=20,scale=6) private BigDecimal totalAmount;
    @Column(nullable=false) private String channel;
    @Column(name="payment_method",nullable=false) private String paymentMethod;
    @Column(nullable=false) private String status;
    @Column(name="reference") private String reference;
    @Column(name="description") private String description;
    @Column(name="idempotency_key",nullable=false) private String idempotencyKey;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="completed_at") private OffsetDateTime completedAt;
    protected Payment(){}
    public Payment(String number,UUID tx,UUID payer,UUID payee,BigDecimal amount,String currency,String idem,String reference){
        this(number,tx,payer,payee,amount,BigDecimal.ZERO,BigDecimal.ZERO,amount,currency,idem,reference);
    }

    public Payment(String number,UUID tx,UUID payer,UUID payee,BigDecimal amount,BigDecimal fee,BigDecimal tax,BigDecimal total,String currency,String idem,String reference){
        this.paymentNumber=number;
        this.transactionId=tx;
        this.payerType="CUSTOMER";
        this.payerId=payer;
        this.payeeType="CUSTOMER";
        this.payeeId=payee;
        this.amount=amount;
        this.feeAmount=fee;
        this.taxAmount=tax;
        this.totalAmount=total;
        this.currencyCode=currency;
        this.channel="WALLET";
        this.paymentMethod="EPAY_WALLET";
        this.status=INITIATED;
        this.idempotencyKey=idem;
        this.reference=reference;
    }
    @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);if(COMPLETED.equals(status))completedAt=createdAt;}
    public void transitionTo(String nextStatus) {
        if (nextStatus == null || nextStatus.isBlank()) throw new IllegalArgumentException("PAYMENT_STATUS_REQUIRED");
        if (status.equals(nextStatus)) return;
        boolean allowed = switch (status) {
            case INITIATED -> nextStatus.equals(REQUIRES_ACTION) || nextStatus.equals(PENDING) || nextStatus.equals(PROCESSING) || nextStatus.equals(FAILED) || nextStatus.equals(CANCELLED);
            case REQUIRES_ACTION -> nextStatus.equals(PENDING) || nextStatus.equals(FAILED) || nextStatus.equals(CANCELLED);
            case PENDING -> nextStatus.equals(PROCESSING) || nextStatus.equals(FAILED) || nextStatus.equals(CANCELLED);
            case PROCESSING -> nextStatus.equals(COMPLETED) || nextStatus.equals(FAILED) || nextStatus.equals(REVERSED);
            case COMPLETED -> nextStatus.equals(PARTIALLY_REFUNDED) || nextStatus.equals(REFUNDED) || nextStatus.equals(REVERSED);
            case PARTIALLY_REFUNDED -> nextStatus.equals(REFUNDED);
            case FAILED, REVERSED, REFUNDED, CANCELLED -> false;
            default -> false;
        };
        if (!allowed) throw new IllegalStateException("INVALID_PAYMENT_STATE_TRANSITION");
        status = nextStatus;
        if (COMPLETED.equals(nextStatus)) completedAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
    }


    public UUID getId(){return id;} public UUID getTransactionId(){return transactionId;} public UUID getPayerId(){return payerId;} public String getPayerType(){return payerType;} public UUID getPayeeId(){return payeeId;} public String getPayeeType(){return payeeType;} public BigDecimal getAmount(){return amount;} public BigDecimal getFeeAmount(){return feeAmount;} public BigDecimal getTaxAmount(){return taxAmount;} public BigDecimal getTotalAmount(){return totalAmount;} public String getCurrencyCode(){return currencyCode;} public String getChannel(){return channel;} public String getPaymentMethod(){return paymentMethod;} public String getStatus(){return status;} public String getPaymentNumber(){return paymentNumber;} public String getReference(){return reference;} public String getDescription(){return description;} public String getIdempotencyKey(){return idempotencyKey;} public OffsetDateTime getCreatedAt(){return createdAt;} public OffsetDateTime getCompletedAt(){return completedAt;}
}