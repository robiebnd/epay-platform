package zw.epay.core.domain;
import jakarta.persistence.*; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="devices",schema="epay_identity")
public class Device {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="user_id",nullable=false) private UUID userId;
 @Column(name="device_identifier",nullable=false) private String deviceIdentifier;
 @Column(name="device_fingerprint") private String deviceFingerprint;
 private String platform; private String model;
 @Column(name="os_version") private String osVersion; @Column(name="app_version") private String appVersion;
 @Column(nullable=false) private boolean trusted; @Column(nullable=false) private String status;
 @Column(name="first_seen_at",nullable=false) private OffsetDateTime firstSeenAt;
 @Column(name="last_seen_at",nullable=false) private OffsetDateTime lastSeenAt;
 @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
 protected Device(){}
 public Device(UUID userId,String identifier,String fingerprint,String platform,String model,String osVersion,String appVersion){this.userId=userId;this.deviceIdentifier=identifier;this.deviceFingerprint=fingerprint;this.platform=platform;this.model=model;this.osVersion=osVersion;this.appVersion=appVersion;this.trusted=false;this.status="ACTIVE";}
 @PrePersist void pre(){var n=OffsetDateTime.now(java.time.ZoneOffset.UTC);firstSeenAt=n;lastSeenAt=n;createdAt=n;}
 public UUID getId(){return id;} public boolean isTrusted(){return trusted;} public void trust(){trusted=true;} public void touch(){lastSeenAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
}
