package zw.epay.core.domain;
import jakarta.persistence.*; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="alerts",schema="epay_aml")
public class AmlAlert {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id; @Column(name="alert_reference",nullable=false,unique=true) private String alertReference; @Column(name="subject_type",nullable=false) private String subjectType; @Column(name="subject_id",nullable=false) private UUID subjectId; @Column(name="transaction_id") private UUID transactionId; @Column(name="alert_type",nullable=false) private String alertType; @Column(nullable=false) private String severity; @Column(nullable=false) private String status; @Column(columnDefinition="jsonb") private String details; @Column(name="created_at",nullable=false) private OffsetDateTime createdAt; @Column(name="resolved_at") private OffsetDateTime resolvedAt;
 protected AmlAlert(){}
 public AmlAlert(String ref,String subjectType,UUID subjectId,UUID tx,String type,String severity,String details){this.alertReference=ref;this.subjectType=subjectType;this.subjectId=subjectId;this.transactionId=tx;this.alertType=type;this.severity=severity;this.status="OPEN";this.details=details;}
 @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public String getAlertReference(){return alertReference;} public String getAlertType(){return alertType;} public String getSeverity(){return severity;} public String getStatus(){return status;}
}