package zw.epay.core.api;

import java.math.BigDecimal;

public record WithdrawalCreateRequest(BigDecimal amount, String currencyCode, String transactionPin, String agentCode) {}
