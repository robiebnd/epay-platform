package zw.epay.core.api;
import java.math.BigDecimal;
public record PayoutCreateRequest(String merchantNumber,String destinationType,String destinationReference,BigDecimal amount,String currencyCode) {}