package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity @Table(name="accounts",schema="epay_ledger")
public class LedgerAccount {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="account_number",nullable=false,unique=true) private String accountNumber;
    @Column(name="account_name",nullable=false) private String accountName;
    @Column(name="account_type",nullable=false) private String accountType;
    @Column(name="owner_type") private String ownerType;
    @Column(name="owner_id") private UUID ownerId;
    @Column(name="currency_code",nullable=false) private String currencyCode;
    @Column(nullable=false) private String status;
    @Column(name="parent_account_id") private UUID parentAccountId;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    protected LedgerAccount(){}
    public LedgerAccount(String accountNumber,String accountName,String accountType,String ownerType,UUID ownerId,String currencyCode){
        this.accountNumber=accountNumber;this.accountName=accountName;this.accountType=accountType;this.ownerType=ownerType;this.ownerId=ownerId;this.currencyCode=currencyCode;this.status="ACTIVE";
    }
    @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
    public UUID getId(){return id;} public String getAccountNumber(){return accountNumber;} public UUID getOwnerId(){return ownerId;} public String getCurrencyCode(){return currencyCode;}
}