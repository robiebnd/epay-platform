package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="credentials", schema="epay_identity")
public class Credential {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="user_id",nullable=false) private UUID userId;
    @Column(name="credential_type",nullable=false,length=30) private String credentialType;
    @Column(name="credential_hash",nullable=false) private String credentialHash;
    @Column(nullable=false,length=30) private String status;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="updated_at",nullable=false) private OffsetDateTime updatedAt;
    @Column(name="last_used_at") private OffsetDateTime lastUsedAt;
    protected Credential(){}
    public Credential(UUID userId,String credentialType,String credentialHash,String status){this.userId=userId;this.credentialType=credentialType;this.credentialHash=credentialHash;this.status=status;}
    @PrePersist void prePersist(){var n=OffsetDateTime.now(java.time.ZoneOffset.UTC);createdAt=n;updatedAt=n;}
    @PreUpdate void preUpdate(){updatedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
    public String getCredentialHash(){return credentialHash;} public UUID getUserId(){return userId;} public void setLastUsedAt(OffsetDateTime v){lastUsedAt=v;}
}