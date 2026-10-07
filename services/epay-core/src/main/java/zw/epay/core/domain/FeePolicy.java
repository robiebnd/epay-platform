package zw.epay.core.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "fee_policies", schema = "epay_payment")
public class FeePolicy {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable=false,unique=true,length=60)
    private String code;

    @Column(nullable=false,length=30)
    private String channel;

    @Column(name="payment_method",nullable=false,length=40)
    private String paymentMethod;

    @Column(name="currency_code",nullable=false,length=3)
    private String currencyCode;

    @Column(name="fixed_fee",nullable=false,precision=20,scale=6)
    private BigDecimal fixedFee = BigDecimal.ZERO;

    @Column(name="percentage_rate",nullable=false,precision=12,scale=6)
    private BigDecimal percentageRate = BigDecimal.ZERO;

    @Column(name="minimum_fee",nullable=false,precision=20,scale=6)
    private BigDecimal minimumFee = BigDecimal.ZERO;

    @Column(name="maximum_fee",precision=20,scale=6)
    private BigDecimal maximumFee;

    @Column(name="tax_rate",nullable=false,precision=12,scale=6)
    private BigDecimal taxRate = BigDecimal.ZERO;

    @Column(nullable=false)
    private boolean active = true;

    @Column(name="effective_from",nullable=false)
    private OffsetDateTime effectiveFrom;

    @Column(name="effective_to")
    private OffsetDateTime effectiveTo;

    protected FeePolicy() {}

    public String getCode(){return code;}
    public String getChannel(){return channel;}
    public String getPaymentMethod(){return paymentMethod;}
    public String getCurrencyCode(){return currencyCode;}
    public BigDecimal getFixedFee(){return fixedFee;}
    public BigDecimal getPercentageRate(){return percentageRate;}
    public BigDecimal getMinimumFee(){return minimumFee;}
    public BigDecimal getMaximumFee(){return maximumFee;}
    public BigDecimal getTaxRate(){return taxRate;}
    public boolean isActive(){return active;}
    public OffsetDateTime getEffectiveFrom(){return effectiveFrom;}
    public OffsetDateTime getEffectiveTo(){return effectiveTo;}
}
