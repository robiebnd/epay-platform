package zw.epay.core.api;

import java.math.BigDecimal;

public record FeeQuoteResponse(
    BigDecimal amount,
    BigDecimal fee,
    BigDecimal tax,
    BigDecimal total,
    String currencyCode,
    String channel,
    String paymentMethod,
    String policyCode
) {}
