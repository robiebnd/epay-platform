package zw.epay.core.domain;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="checkout_sessions",schema="epay_gateway")
public class CheckoutSession {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="checkout_reference",nullable=false,unique=true) private String checkoutReference;
 @Column(name="merchant_id",nullable=false) private UUID merchantId;
 @Column(nullable=false,precision=20,scale=6) private BigDecimal amount;
 @Column(name="currency_code",nullable=false) private String currencyCode;
 @Column(name="fee_amount",nullable=false,precision=20,scale=6) private BigDecimal feeAmount=BigDecimal.ZERO;
 @Column(name="tax_amount",nullable=false,precision=20,scale=6) private BigDecimal taxAmount=BigDecimal.ZERO;
 @Column(name="total_amount",nullable=false,precision=20,scale=6) private BigDecimal totalAmount;
 @Column(nullable=false) private String status;
 @Column(name="success_url") private String successUrl; @Column(name="cancel_url") private String cancelUrl; @Column(name="webhook_url") private String webhookUrl;
 @Column(name="idempotency_key",nullable=false) private String idempotencyKey;
 @Column(name="customer_id") private UUID customerId; @Column(name="payment_id") private UUID paymentId;
 @Column(name="risk_status") private String riskStatus; @Column(name="rail_status") private String railStatus;
 @Column(name="created_at",nullable=false) private OffsetDateTime createdAt; @Column(name="expires_at") private OffsetDateTime expiresAt; @Column(name="completed_at") private OffsetDateTime completedAt;
 protected CheckoutSession(){}
 public CheckoutSession(String ref,UUID merchantId,BigDecimal amount,String currency,BigDecimal fee,BigDecimal tax,String idem,String success,String cancel,String webhook,OffsetDateTime expires){
   this.checkoutReference=ref;this.merchantId=merchantId;this.amount=amount;this.currencyCode=currency;this.feeAmount=fee;this.taxAmount=tax;this.totalAmount=amount.add(fee).add(tax);this.status="CREATED";this.idempotencyKey=idem;this.successUrl=success;this.cancelUrl=cancel;this.webhookUrl=webhook;this.expiresAt=expires;
 }
 @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public void markCustomer(UUID id){this.customerId=id;}
 public void markCaptured(UUID paymentId,String riskStatus,String railStatus){this.paymentId=paymentId;this.riskStatus=riskStatus;this.railStatus=railStatus;this.status="COMPLETED";this.completedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public void markExpired(){this.status="EXPIRED";}
 public OffsetDateTime getExpiresAt(){return expiresAt;}
 public void markFailed(String riskStatus,String railStatus){this.riskStatus=riskStatus;this.railStatus=railStatus;this.status="FAILED";}
 public UUID getId(){return id;} public String getCheckoutReference(){return checkoutReference;} public UUID getMerchantId(){return merchantId;} public BigDecimal getAmount(){return amount;} public BigDecimal getFeeAmount(){return feeAmount;} public BigDecimal getTaxAmount(){return taxAmount;} public BigDecimal getTotalAmount(){return totalAmount;} public String getCurrencyCode(){return currencyCode;} public String getStatus(){return status;} public String getIdempotencyKey(){return idempotencyKey;} public UUID getCustomerId(){return customerId;} public UUID getPaymentId(){return paymentId;} public String getRiskStatus(){return riskStatus;} public String getRailStatus(){return railStatus;}
}