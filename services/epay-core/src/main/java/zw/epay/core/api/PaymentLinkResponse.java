package zw.epay.core.api;
import java.math.BigDecimal; import java.time.OffsetDateTime;
public record PaymentLinkResponse(String linkReference,BigDecimal amount,String currencyCode,String description,String status,OffsetDateTime expiresAt){}