package zw.epay.core.api;
import java.math.BigDecimal;
public record ProviderTransactionRequest(String providerCode,String internalReference,String externalReference,String operation,String status,BigDecimal amount,String currencyCode){}