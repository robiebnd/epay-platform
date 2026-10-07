package zw.epay.core.api;
import java.math.BigDecimal; import java.time.OffsetDateTime;
public record InvoiceCreateRequest(String merchantNumber,String customerReference,String description,BigDecimal amount,String currencyCode,OffsetDateTime dueAt) {}