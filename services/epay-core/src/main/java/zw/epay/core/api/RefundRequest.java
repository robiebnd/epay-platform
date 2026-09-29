package zw.epay.core.api;

import java.math.BigDecimal;

public record RefundRequest(
    BigDecimal amount,
    String currencyCode,
    String reason
) {}
