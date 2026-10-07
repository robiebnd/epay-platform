package zw.epay.core.api;
import java.math.BigDecimal; import java.time.OffsetDateTime; import java.util.UUID;
public record SettlementExceptionResponse(UUID id,String exceptionReference,UUID batchId,String exceptionType,BigDecimal expectedAmount,BigDecimal actualAmount,String status,String details,OffsetDateTime resolvedAt){}