package zw.epay.core.domain;
import jakarta.persistence.*; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="sessions",schema="epay_identity")
public class Session {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="user_id",nullable=false) private UUID userId; @Column(name="device_id") private UUID deviceId;
 @Column(name="session_reference",nullable=false,unique=true) private String sessionReference; @Column(nullable=false) private String status;
 @Column(name="created_at",nullable=false) private OffsetDateTime createdAt; @Column(name="expires_at",nullable=false) private OffsetDateTime expiresAt;
 @Column(name="revoked_at") private OffsetDateTime revokedAt; @Column(name="last_activity_at") private OffsetDateTime lastActivityAt;
    @Column(name="refresh_token_hash",length=128) private String refreshTokenHash;
    @Column(name="refresh_expires_at") private OffsetDateTime refreshExpiresAt;
 protected Session(){}
 public Session(UUID userId,UUID deviceId,String reference,OffsetDateTime expiresAt){this.userId=userId;this.deviceId=deviceId;this.sessionReference=reference;this.status="ACTIVE";this.expiresAt=expiresAt;}
 @PrePersist void pre(){var n=OffsetDateTime.now(java.time.ZoneOffset.UTC);createdAt=n;lastActivityAt=n;}
 public UUID getId(){return id;} public UUID getUserId(){return userId;} public UUID getDeviceId(){return deviceId;} public String getSessionReference(){return sessionReference;} public String getStatus(){return status;} public OffsetDateTime getExpiresAt(){return expiresAt;} public String getRefreshTokenHash(){return refreshTokenHash;} public OffsetDateTime getRefreshExpiresAt(){return refreshExpiresAt;} public void setRefreshToken(String hash,OffsetDateTime expiry){refreshTokenHash=hash;refreshExpiresAt=expiry;}
 public void touch(){lastActivityAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);} public void revoke(){status="REVOKED";revokedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
}
