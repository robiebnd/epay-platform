package zw.epay.core.domain;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="invoices",schema="epay_business")
public class Invoice {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="invoice_number",nullable=false,unique=true) private String invoiceNumber; @Column(name="merchant_id",nullable=false) private UUID merchantId; @Column(name="customer_reference") private String customerReference; @Column private String description;
 @Column(nullable=false,precision=20,scale=6) private BigDecimal amount; @Column(name="currency_code",nullable=false) private String currencyCode; @Column(nullable=false) private String status; @Column(name="checkout_reference") private String checkoutReference;
 @Column(name="due_at") private OffsetDateTime dueAt; @Column(name="created_at",nullable=false) private OffsetDateTime createdAt; @Column(name="paid_at") private OffsetDateTime paidAt;
 protected Invoice(){}
 public Invoice(String number,UUID merchantId,String customerReference,String description,BigDecimal amount,String currency,OffsetDateTime dueAt){this.invoiceNumber=number;this.merchantId=merchantId;this.customerReference=customerReference;this.description=description;this.amount=amount;this.currencyCode=currency;this.dueAt=dueAt;this.status="OPEN";}
 @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public String getInvoiceNumber(){return invoiceNumber;} public UUID getMerchantId(){return merchantId;} public BigDecimal getAmount(){return amount;} public String getCurrencyCode(){return currencyCode;} public String getStatus(){return status;} public String getCustomerReference(){return customerReference;} public OffsetDateTime getDueAt(){return dueAt;}
}