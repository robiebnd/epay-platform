package zw.epay.core.api;
import java.math.BigDecimal;
public record CheckoutCreateRequest(String merchantNumber,BigDecimal amount,String currencyCode,String reference,String successUrl,String cancelUrl,String webhookUrl) {}