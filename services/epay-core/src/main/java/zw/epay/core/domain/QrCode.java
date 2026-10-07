package zw.epay.core.domain;
import jakarta.persistence.*; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="codes",schema="epay_qr")
public class QrCode {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="merchant_id",nullable=false) private UUID merchantId;
 @Column(name="terminal_id") private UUID terminalId;
 @Column(name="qr_reference",nullable=false,unique=true) private String qrReference;
 @Column(nullable=false,columnDefinition="TEXT") private String payload;
 @Column(nullable=false) private String mode;
 @Column(name="currency_code",nullable=false) private String currencyCode;
 @Column(name="fixed_amount",precision=20,scale=6) private java.math.BigDecimal fixedAmount;
 @Column(nullable=false) private String status;
 @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
 @Column(name="expires_at") private OffsetDateTime expiresAt;
 protected QrCode(){}
 public QrCode(UUID merchantId,String reference,String payload,String mode,String currency,java.math.BigDecimal amount,OffsetDateTime expiresAt){this.merchantId=merchantId;this.qrReference=reference;this.payload=payload;this.mode=mode;this.currencyCode=currency;this.fixedAmount=amount;this.status="ACTIVE";this.expiresAt=expiresAt;}
 @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public UUID getMerchantId(){return merchantId;} public String getQrReference(){return qrReference;} public String getPayload(){return payload;} public String getMode(){return mode;} public String getCurrencyCode(){return currencyCode;} public java.math.BigDecimal getFixedAmount(){return fixedAmount;} public String getStatus(){return status;} public OffsetDateTime getExpiresAt(){return expiresAt;}
}