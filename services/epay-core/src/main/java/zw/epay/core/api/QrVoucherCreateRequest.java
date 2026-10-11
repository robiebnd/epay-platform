package zw.epay.core.api;

import java.math.BigDecimal;

public record QrVoucherCreateRequest(
    BigDecimal amount,
    String currencyCode,
    String password,
    String transactionPin,
    Integer expiresInMinutes
) {}