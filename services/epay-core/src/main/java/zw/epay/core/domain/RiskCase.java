package zw.epay.core.domain;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="risk_cases",schema="epay_risk")
public class RiskCase {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id; @Column(name="case_reference",nullable=false,unique=true) private String caseReference; @Column(name="subject_type",nullable=false) private String subjectType; @Column(name="subject_id",nullable=false) private UUID subjectId; @Column(name="transaction_id") private UUID transactionId;
 @Column(name="risk_score",nullable=false) private BigDecimal riskScore; @Column(name="risk_level",nullable=false) private String riskLevel; @Column(nullable=false) private String status; @Column(name="reason_code") private String reasonCode; @Column(name="created_at",nullable=false) private OffsetDateTime createdAt; @Column(name="resolved_at") private OffsetDateTime resolvedAt;
 protected RiskCase(){}
 public RiskCase(String ref,String subjectType,UUID subjectId,UUID tx,BigDecimal score,String level,String reason){this.caseReference=ref;this.subjectType=subjectType;this.subjectId=subjectId;this.transactionId=tx;this.riskScore=score;this.riskLevel=level;this.reasonCode=reason;this.status="OPEN";}
 @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public String getCaseReference(){return caseReference;} public String getRiskLevel(){return riskLevel;} public String getStatus(){return status;} public BigDecimal getRiskScore(){return riskScore;}
}