package zw.epay.core.api;
import java.util.UUID;
public record MerchantResponse(UUID id,String merchantNumber,String legalName,String displayName,String status,String settlementCurrency,String mcc) {}