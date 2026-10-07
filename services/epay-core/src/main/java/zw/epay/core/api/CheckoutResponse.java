package zw.epay.core.api;
import java.math.BigDecimal;
public record CheckoutResponse(String checkoutReference,BigDecimal amount,BigDecimal fee,BigDecimal tax,BigDecimal total,String currencyCode,String status) {}