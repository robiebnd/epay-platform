package zw.epay.core.api;

import java.math.BigDecimal;

public record TransferResponse(
    String paymentNumber,
    String transactionNumber,
    String status,
    String currencyCode,
    BigDecimal amount
) {}
