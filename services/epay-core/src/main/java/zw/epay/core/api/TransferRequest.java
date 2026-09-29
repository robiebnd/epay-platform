package zw.epay.core.api;

import java.math.BigDecimal;

public record TransferRequest(
    String recipientWalletNumber,
    BigDecimal amount,
    String currencyCode,
    String reference
) {}
