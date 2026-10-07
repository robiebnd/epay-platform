package zw.epay.core.api;
public record MerchantCreateRequest(String legalName,String displayName,String settlementCurrency,String mcc) {}