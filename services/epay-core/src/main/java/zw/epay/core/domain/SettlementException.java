package zw.epay.core.domain;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="exceptions",schema="epay_settlement")
public class SettlementException {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="exception_reference",nullable=false,unique=true) private String exceptionReference;
 @Column(name="batch_id") private UUID batchId; @Column(name="transaction_id") private UUID transactionId;
 @Column(name="exception_type",nullable=false) private String exceptionType; @Column(name="expected_amount") private BigDecimal expectedAmount; @Column(name="actual_amount") private BigDecimal actualAmount;
 @Column(nullable=false) private String status; @Column(columnDefinition="jsonb") private String details;
 @Column(name="created_at",nullable=false) private OffsetDateTime createdAt; @Column(name="resolved_at") private OffsetDateTime resolvedAt;
 protected SettlementException(){}
 public SettlementException(UUID batchId,UUID transactionId,String type,BigDecimal expected,BigDecimal actual,String details){this.batchId=batchId;this.transactionId=transactionId;this.exceptionType=type;this.expectedAmount=expected;this.actualAmount=actual;this.details=details;this.exceptionReference="SEX-"+UUID.randomUUID().toString().replace("-","").substring(0,18).toUpperCase();this.status="OPEN";}
 @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public String getExceptionReference(){return exceptionReference;} public UUID getBatchId(){return batchId;} public String getExceptionType(){return exceptionType;} public BigDecimal getExpectedAmount(){return expectedAmount;} public BigDecimal getActualAmount(){return actualAmount;} public String getStatus(){return status;} public String getDetails(){return details;} public OffsetDateTime getResolvedAt(){return resolvedAt;}
 public void resolve(){status="RESOLVED";resolvedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
}