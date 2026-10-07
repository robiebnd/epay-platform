package zw.epay.core.api;
import java.math.BigDecimal;
public record QrCreateRequest(String merchantNumber,String mode,String currencyCode,BigDecimal fixedAmount) {}