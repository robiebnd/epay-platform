package zw.epay.core.api;
import java.util.UUID;
public record SettlementBatchResponse(UUID id,String batchReference,String currencyCode,String status){}