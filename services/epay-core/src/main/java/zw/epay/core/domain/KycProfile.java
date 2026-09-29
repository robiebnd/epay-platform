package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity @Table(name="kyc_profiles",schema="epay_kyc")
public class KycProfile {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="subject_type",nullable=false,length=30) private String subjectType;
    @Column(name="subject_id",nullable=false) private UUID subjectId;
    @Column(name="kyc_level",nullable=false,length=30) private String kycLevel;
    @Column(nullable=false,length=30) private String status;
    @Column(name="risk_rating",nullable=false,length=30) private String riskRating;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="updated_at",nullable=false) private OffsetDateTime updatedAt;
    protected KycProfile(){}
    public KycProfile(UUID subjectId){this.subjectType="CUSTOMER";this.subjectId=subjectId;this.kycLevel="L0";this.status="PENDING";this.riskRating="LOW";}
    @PrePersist @PreUpdate void timestamps(){var n=OffsetDateTime.now(java.time.ZoneOffset.UTC);if(createdAt==null)createdAt=n;updatedAt=n;}
}