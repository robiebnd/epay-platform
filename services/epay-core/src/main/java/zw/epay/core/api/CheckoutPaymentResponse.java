package zw.epay.core.api;
import java.math.BigDecimal;
public record CheckoutPaymentResponse(String checkoutReference,String status,BigDecimal amount,BigDecimal fee,BigDecimal tax,BigDecimal total,String currencyCode,String riskStatus,String railStatus,String paymentNumber) {}