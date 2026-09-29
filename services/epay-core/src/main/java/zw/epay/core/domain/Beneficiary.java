package zw.epay.core.domain;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;
@Entity @Table(name="beneficiaries",schema="epay_customer")
public class Beneficiary {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="customer_id",nullable=false) private UUID customerId;
 @Column(name="wallet_number",nullable=false,length=40) private String walletNumber;
 @Column(nullable=false,length=80) private String nickname;
 @Column(nullable=false,length=30) private String status;
 @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
 @Column(name="updated_at",nullable=false) private OffsetDateTime updatedAt;
 protected Beneficiary(){}
 public Beneficiary(UUID customerId,String walletNumber,String nickname){this.customerId=customerId;this.walletNumber=walletNumber;this.nickname=nickname;this.status="ACTIVE";}
 @PrePersist void p(){var n=OffsetDateTime.now(java.time.ZoneOffset.UTC);createdAt=n;updatedAt=n;}
 @PreUpdate void u(){updatedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public String getWalletNumber(){return walletNumber;} public String getNickname(){return nickname;} public String getStatus(){return status;}
 public void deactivate(){status="INACTIVE";}
}