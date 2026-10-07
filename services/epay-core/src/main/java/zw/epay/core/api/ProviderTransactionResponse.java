package zw.epay.core.api;
import java.math.BigDecimal; import java.util.UUID;
public record ProviderTransactionResponse(UUID id,String providerCode,String internalReference,String externalReference,String operation,String status,BigDecimal amount,String currencyCode){}