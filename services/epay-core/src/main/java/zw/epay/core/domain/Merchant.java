package zw.epay.core.domain;
import jakarta.persistence.*; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="merchants",schema="epay_merchant")
public class Merchant {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="merchant_number",nullable=false,unique=true) private String merchantNumber;
 @Column(name="customer_id") private UUID customerId;
 @Column(name="legal_name",nullable=false) private String legalName;
 @Column(name="display_name",nullable=false) private String displayName;
 @Column(nullable=false) private String status;
 @Column(name="settlement_currency",nullable=false) private String settlementCurrency;
 @Column(length=4) private String mcc;
 @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
 @Column(name="updated_at",nullable=false) private OffsetDateTime updatedAt;
 protected Merchant(){}
 public Merchant(String number,UUID customerId,String legalName,String displayName,String currency,String mcc){this.merchantNumber=number;this.customerId=customerId;this.legalName=legalName;this.displayName=displayName;this.settlementCurrency=currency;this.mcc=mcc;this.status="ACTIVE";}
 @PrePersist void p(){var n=OffsetDateTime.now(java.time.ZoneOffset.UTC);createdAt=n;updatedAt=n;} @PreUpdate void u(){updatedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public String getMerchantNumber(){return merchantNumber;} public UUID getCustomerId(){return customerId;} public String getLegalName(){return legalName;} public String getDisplayName(){return displayName;} public String getStatus(){return status;} public String getSettlementCurrency(){return settlementCurrency;} public String getMcc(){return mcc;}
}