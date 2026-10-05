package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="otp_challenges",schema="epay_identity")
public class OtpChallenge {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="user_id",nullable=false) private UUID userId;
    @Column(name="contact_id",nullable=false) private UUID contactId;
    @Column(nullable=false,length=40) private String purpose;
    @Column(name="code_hash",nullable=false) private String codeHash;
    @Column(nullable=false,length=20) private String status;
    @Column(name="expires_at",nullable=false) private OffsetDateTime expiresAt;
    @Column(nullable=false) private int attempts;
    @Column(name="max_attempts",nullable=false) private int maxAttempts;
    @Column(name="device_identifier") private String deviceIdentifier;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="verified_at") private OffsetDateTime verifiedAt;
    protected OtpChallenge(){}

    @PrePersist
    protected void onCreate(){
        if(createdAt==null){
            createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);
        }
    }

    public OtpChallenge(UUID userId,UUID contactId,String purpose,String codeHash,OffsetDateTime expiresAt){this(userId,contactId,purpose,codeHash,expiresAt,null);}
    public OtpChallenge(UUID userId,UUID contactId,String purpose,String codeHash,OffsetDateTime expiresAt,String deviceIdentifier){this.userId=userId;this.contactId=contactId;this.purpose=purpose;this.codeHash=codeHash;this.status="PENDING";this.expiresAt=expiresAt;this.maxAttempts=5;this.deviceIdentifier=deviceIdentifier;}
    public UUID getId(){return id;} public UUID getUserId(){return userId;} public String getPurpose(){return purpose;} public String getDeviceIdentifier(){return deviceIdentifier;} public UUID getContactId(){return contactId;} public String getCodeHash(){return codeHash;} public String getStatus(){return status;} public OffsetDateTime getExpiresAt(){return expiresAt;} public int getAttempts(){return attempts;}
    public void failAttempt(){attempts++;if(attempts>=maxAttempts)status="LOCKED";}
    public void verify(){status="VERIFIED";verifiedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
}
