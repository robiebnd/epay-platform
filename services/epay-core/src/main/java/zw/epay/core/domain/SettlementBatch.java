package zw.epay.core.domain;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="batches",schema="epay_settlement")
public class SettlementBatch {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id; @Column(name="batch_reference",nullable=false,unique=true) private String batchReference; @Column(name="currency_code",nullable=false) private String currencyCode;
 @Column(nullable=false) private BigDecimal grossAmount=BigDecimal.ZERO; @Column(nullable=false) private BigDecimal feeAmount=BigDecimal.ZERO; @Column(nullable=false) private BigDecimal netAmount=BigDecimal.ZERO; @Column(nullable=false) private int itemCount; @Column(nullable=false) private String status;
 @Column(name="period_start",nullable=false) private OffsetDateTime periodStart; @Column(name="period_end",nullable=false) private OffsetDateTime periodEnd; @Column(name="created_at",nullable=false) private OffsetDateTime createdAt; @Column(name="completed_at") private OffsetDateTime completedAt;
 protected SettlementBatch(){} public SettlementBatch(String ref,String currency,OffsetDateTime start,OffsetDateTime end){batchReference=ref;currencyCode=currency;periodStart=start;periodEnd=end;status="OPEN";} @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public String getBatchReference(){return batchReference;} public String getCurrencyCode(){return currencyCode;} public String getStatus(){return status;} public OffsetDateTime getPeriodStart(){return periodStart;} public OffsetDateTime getPeriodEnd(){return periodEnd;} public BigDecimal getGrossAmount(){return grossAmount;} public BigDecimal getFeeAmount(){return feeAmount;} public BigDecimal getNetAmount(){return netAmount;} public int getItemCount(){return itemCount;} public OffsetDateTime getCompletedAt(){return completedAt;}
 public void summarize(BigDecimal gross,BigDecimal fees,int count){grossAmount=gross;feeAmount=fees;netAmount=gross.subtract(fees);itemCount=count;}
 public void complete(){status="COMPLETED";completedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
}