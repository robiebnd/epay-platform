package zw.epay.core.api;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
public record PaymentDetailResponse(String paymentNumber,String transactionNumber,String status,String channel,String paymentMethod,String payerType,String payeeType,BigDecimal amount,BigDecimal feeAmount,BigDecimal taxAmount,BigDecimal totalAmount,String currencyCode,String reference,String description,OffsetDateTime createdAt,OffsetDateTime completedAt) {}