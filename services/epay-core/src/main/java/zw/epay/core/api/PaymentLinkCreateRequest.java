package zw.epay.core.api;
import java.math.BigDecimal; import java.time.OffsetDateTime;
public record PaymentLinkCreateRequest(String merchantNumber,BigDecimal amount,String currencyCode,String description,OffsetDateTime expiresAt){}