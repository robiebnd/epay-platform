package zw.epay.core.domain;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="items",schema="epay_settlement",uniqueConstraints=@UniqueConstraint(name="uk_settlement_item_batch_payment",columnNames={"batch_id","payment_id"}))
public class SettlementItem {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="batch_id",nullable=false) private UUID batchId;
 @Column(name="payment_id",nullable=false) private UUID paymentId;
 @Column(name="payment_number",nullable=false) private String paymentNumber;
 @Column(nullable=false,precision=20,scale=6) private BigDecimal amount;
 @Column(name="fee_amount",nullable=false,precision=20,scale=6) private BigDecimal feeAmount;
 @Column(name="net_amount",nullable=false,precision=20,scale=6) private BigDecimal netAmount;
 @Column(name="currency_code",nullable=false,length=3) private String currencyCode;
 @Column(nullable=false) private String status="PENDING";
 @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
 @Column(name="settled_at") private OffsetDateTime settledAt;
 protected SettlementItem(){}
 public SettlementItem(UUID batchId,UUID paymentId,String number,BigDecimal amount,BigDecimal fee,BigDecimal net,String currency){this.batchId=batchId;this.paymentId=paymentId;paymentNumber=number;this.amount=amount;feeAmount=fee;netAmount=net;currencyCode=currency;}
 public void markSettled(){status="SETTLED";settledAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public UUID getBatchId(){return batchId;} public UUID getPaymentId(){return paymentId;} public BigDecimal getAmount(){return amount;} public BigDecimal getFeeAmount(){return feeAmount;} public BigDecimal getNetAmount(){return netAmount;} public String getCurrencyCode(){return currencyCode;} public String getStatus(){return status;}
}