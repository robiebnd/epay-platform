package zw.epay.core.domain;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="payouts",schema="epay_business")
public class Payout {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="payout_reference",nullable=false,unique=true) private String payoutReference; @Column(name="merchant_id",nullable=false) private UUID merchantId;
 @Column(name="destination_type",nullable=false) private String destinationType; @Column(name="destination_reference",nullable=false) private String destinationReference;
 @Column(nullable=false,precision=20,scale=6) private BigDecimal amount; @Column(name="currency_code",nullable=false) private String currencyCode; @Column(name="fee_amount",nullable=false) private BigDecimal feeAmount=BigDecimal.ZERO;
 @Column(nullable=false) private String status; @Column(name="idempotency_key",nullable=false) private String idempotencyKey; @Column(name="created_at",nullable=false) private OffsetDateTime createdAt; @Column(name="completed_at") private OffsetDateTime completedAt;
 protected Payout(){}
 public Payout(String ref,UUID merchantId,String type,String destination,BigDecimal amount,String currency,String idem){this.payoutReference=ref;this.merchantId=merchantId;this.destinationType=type;this.destinationReference=destination;this.amount=amount;this.currencyCode=currency;this.idempotencyKey=idem;this.status="PENDING";}
 @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public String getPayoutReference(){return payoutReference;} public UUID getMerchantId(){return merchantId;} public BigDecimal getAmount(){return amount;} public String getCurrencyCode(){return currencyCode;} public String getStatus(){return status;}
}