package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="users", schema="epay_identity")
public class IdentityUser {
    @Id @GeneratedValue(strategy=GenerationType.UUID)
    private UUID id;
    @Column(name="user_number", nullable=false, unique=true, length=32) private String userNumber;
    @Column(name="user_type", nullable=false, length=30) private String userType;
    @Column(nullable=false, length=30) private String status;
    @Column(name="created_at", nullable=false) private OffsetDateTime createdAt;
    @Column(name="updated_at", nullable=false) private OffsetDateTime updatedAt;
    @Column(name="last_login_at") private OffsetDateTime lastLoginAt;
    @Column(name="failed_login_attempts",nullable=false) private int failedLoginAttempts;
    @Column(name="locked_until") private OffsetDateTime lockedUntil;
    @Column(name="failed_transaction_pin_attempts",nullable=false) private int failedTransactionPinAttempts;
    @Column(name="transaction_pin_locked_until") private OffsetDateTime transactionPinLockedUntil;
    protected IdentityUser() {}
    public IdentityUser(String userNumber,String userType,String status){this.userNumber=userNumber;this.userType=userType;this.status=status;}
    @PrePersist void prePersist(){var now=OffsetDateTime.now(java.time.ZoneOffset.UTC);createdAt=now;updatedAt=now;}
    @PreUpdate void preUpdate(){updatedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
    public UUID getId(){return id;} public String getUserNumber(){return userNumber;} public String getUserType(){return userType;} public String getStatus(){return status;}
    public void setLastLoginAt(OffsetDateTime v){lastLoginAt=v; failedLoginAttempts=0; lockedUntil=null;}
    public boolean loginLocked(){return lockedUntil!=null && lockedUntil.isAfter(OffsetDateTime.now(java.time.ZoneOffset.UTC));}
    public void failedLogin(){failedLoginAttempts++; if(failedLoginAttempts>=5) lockedUntil=OffsetDateTime.now(java.time.ZoneOffset.UTC).plusMinutes(15);}
    public int getFailedLoginAttempts(){return failedLoginAttempts;}
    public boolean transactionPinLocked(){return transactionPinLockedUntil!=null&&transactionPinLockedUntil.isAfter(OffsetDateTime.now(java.time.ZoneOffset.UTC));}
    public void failedTransactionPin(){failedTransactionPinAttempts++;if(failedTransactionPinAttempts>=5)transactionPinLockedUntil=OffsetDateTime.now(java.time.ZoneOffset.UTC).plusMinutes(15);}
    public void successfulTransactionPin(){failedTransactionPinAttempts=0;transactionPinLockedUntil=null;}
}