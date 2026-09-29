package zw.epay.core.api;

import java.math.BigDecimal;

public record FundingResponse(
    String fundingNumber,
    String transactionNumber,
    String status,
    String currencyCode,
    BigDecimal amount
) {}
