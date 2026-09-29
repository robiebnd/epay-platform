package zw.epay.core.api;

import java.math.BigDecimal;

public record RefundResponse(
    String refundNumber,
    String paymentNumber,
    String transactionNumber,
    String status,
    BigDecimal amount,
    String currencyCode,
    BigDecimal remainingRefundableAmount
) {}
