package zw.epay.core.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity @Table(name="payments",schema="epay_payment")
public class Payment {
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
        this.paymentNumber=number;this.transactionId=tx;this.payerType="CUSTOMER";this.payerId=payer;this.payeeType="CUSTOMER";this.payeeId=payee;this.amount=amount;this.totalAmount=amount;this.currencyCode=currency;this.channel="WALLET";this.paymentMethod="EPAY_WALLET";this.status="COMPLETED";this.idempotencyKey=idem;this.reference=reference;
    }
    @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);completedAt=createdAt;}
    public UUID getId(){return id;} public UUID getPayerId(){return payerId;} public UUID getPayeeId(){return payeeId;} public BigDecimal getAmount(){return amount;} public String getCurrencyCode(){return currencyCode;} public String getStatus(){return status;} public String getPaymentNumber(){return paymentNumber;}
}