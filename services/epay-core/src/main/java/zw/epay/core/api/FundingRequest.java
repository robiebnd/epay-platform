package zw.epay.core.api;

import java.math.BigDecimal;

public record FundingRequest(BigDecimal amount, String currencyCode, String reference) {}
