package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity @Table(name="wallets",schema="epay_wallet")
public class Wallet {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="wallet_number",nullable=false,unique=true) private String walletNumber;
    @Column(name="owner_type",nullable=false,length=30) private String ownerType;
    @Column(name="owner_id",nullable=false) private UUID ownerId;
    @Column(name="currency_code",nullable=false,length=3) private String currencyCode;
    @Column(name="wallet_type",nullable=false,length=30) private String walletType;
    @Column(nullable=false,length=30) private String status;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="updated_at",nullable=false) private OffsetDateTime updatedAt;
    protected Wallet(){}
    public Wallet(String walletNumber,UUID ownerId,String currencyCode){this.walletNumber=walletNumber;this.ownerType="CUSTOMER";this.ownerId=ownerId;this.currencyCode=currencyCode;this.walletType="PERSONAL";this.status="ACTIVE";}
    @PrePersist @PreUpdate void timestamps(){var n=OffsetDateTime.now(java.time.ZoneOffset.UTC);if(createdAt==null)createdAt=n;updatedAt=n;}
    public UUID getId(){return id;} public UUID getOwnerId(){return ownerId;} public String getCurrencyCode(){return currencyCode;} public String getWalletNumber(){return walletNumber;}
}