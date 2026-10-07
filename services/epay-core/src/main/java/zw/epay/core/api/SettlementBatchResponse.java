package zw.epay.core.api;
import java.math.BigDecimal; import java.time.OffsetDateTime; import java.util.UUID;
public record SettlementBatchResponse(UUID id,String batchReference,String currencyCode,String status,BigDecimal grossAmount,BigDecimal feeAmount,BigDecimal netAmount,int itemCount,OffsetDateTime completedAt,UUID transactionId,String transactionNumber){}