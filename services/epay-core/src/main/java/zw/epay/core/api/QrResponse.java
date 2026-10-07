package zw.epay.core.api;
import java.math.BigDecimal; import java.time.OffsetDateTime; import java.util.UUID;
public record QrResponse(UUID id,String qrReference,String payload,String mode,String currencyCode,BigDecimal fixedAmount,String status,OffsetDateTime expiresAt) {}