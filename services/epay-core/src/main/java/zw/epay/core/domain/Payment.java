package zw.epay.core.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity @Table(name="payments",schema="epay_payment")
public class Payment {
    public static final String INITIATED="INITIATED", REQUIRES_ACTION="REQUIRES_ACTION", PENDING="PENDING",
            PROCESSING="PROCESSING", COMPLETED="COMPLETED", FAILED="FAILED", REVERSED="REVERSED",
            REFUNDED="REFUNDED", PARTIALLY_REFUNDED="PARTIALLY_REFUNDED", CANCELLED="CANCELLED",
            AUTHORIZED="AUTHORIZED", UNKNOWN="UNKNOWN", EXPIRED="EXPIRED", DISPUTED="DISPUTED";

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
        this(number,tx,"CUSTOMER",payer,"CUSTOMER",payee,amount,BigDecimal.ZERO,BigDecimal.ZERO,amount,currency,idem,reference);
    }

    public Payment(String number,UUID tx,String payerType,UUID payer,String payeeType,UUID payee,
                   BigDecimal amount,BigDecimal fee,BigDecimal tax,BigDecimal total,String currency,String idem,String reference){
        this.paymentNumber=number; this.transactionId=tx;
        this.payerType=payerType; this.payerId=payer;
        this.payeeType=payeeType; this.payeeId=payee;
        this.amount=amount; this.feeAmount=fee; this.taxAmount=tax; this.totalAmount=total;
        this.currencyCode=currency; this.channel="GATEWAY"; this.paymentMethod="EPAY_WALLET";
        this.status=INITIATED; this.idempotencyKey=idem; this.reference=reference;
    }

    @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}

    public void transitionTo(String nextStatus){
        if(nextStatus==null||nextStatus.isBlank()) throw new IllegalArgumentException("PAYMENT_STATUS_REQUIRED");
        if(status.equals(nextStatus)) return;
        // Payment state machine v2. COMPLETED is the "succeeded" state. UNKNOWN (provider outcome not
        // known) can only be resolved to COMPLETED or FAILED by a provider query or reconciliation.
        // Terminal states never move back to PROCESSING.
        boolean allowed=switch(status){
            case INITIATED -> java.util.Set.of(REQUIRES_ACTION,PENDING,PROCESSING,FAILED,CANCELLED,EXPIRED).contains(nextStatus);
            case REQUIRES_ACTION -> java.util.Set.of(PENDING,PROCESSING,FAILED,CANCELLED,EXPIRED).contains(nextStatus);
            case PENDING -> java.util.Set.of(PROCESSING,FAILED,CANCELLED,EXPIRED).contains(nextStatus);
            case PROCESSING -> java.util.Set.of(AUTHORIZED,COMPLETED,FAILED,UNKNOWN,REVERSED).contains(nextStatus);
            case AUTHORIZED -> java.util.Set.of(COMPLETED,FAILED,CANCELLED,EXPIRED).contains(nextStatus);
            case UNKNOWN -> java.util.Set.of(COMPLETED,FAILED).contains(nextStatus);
            case COMPLETED -> java.util.Set.of(PARTIALLY_REFUNDED,REFUNDED,REVERSED,DISPUTED).contains(nextStatus);
            case PARTIALLY_REFUNDED -> java.util.Set.of(REFUNDED,DISPUTED).contains(nextStatus);
            case DISPUTED -> java.util.Set.of(COMPLETED,REFUNDED,REVERSED).contains(nextStatus);
            case FAILED,REVERSED,REFUNDED,CANCELLED,EXPIRED -> false;
            default -> false;
        };
        if(!allowed) throw new IllegalStateException("INVALID_PAYMENT_STATE_TRANSITION");
        status=nextStatus;
        if(COMPLETED.equals(nextStatus)) completedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);
    }

    public UUID getId(){return id;} public UUID getTransactionId(){return transactionId;}
    public UUID getPayerId(){return payerId;} public String getPayerType(){return payerType;}
    public UUID getPayeeId(){return payeeId;} public String getPayeeType(){return payeeType;}
    public BigDecimal getAmount(){return amount;} public BigDecimal getFeeAmount(){return feeAmount;}
    public BigDecimal getTaxAmount(){return taxAmount;} public BigDecimal getTotalAmount(){return totalAmount;}
    public String getCurrencyCode(){return currencyCode;} public String getChannel(){return channel;}
    public String getPaymentMethod(){return paymentMethod;} public String getStatus(){return status;}
    public String getPaymentNumber(){return paymentNumber;} public String getReference(){return reference;}
    public String getDescription(){return description;} public String getIdempotencyKey(){return idempotencyKey;}
    public OffsetDateTime getCreatedAt(){return createdAt;} public OffsetDateTime getCompletedAt(){return completedAt;}
}