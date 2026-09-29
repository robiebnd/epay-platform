package zw.epay.core.api;

import java.math.BigDecimal;

public record WalletResponse(
    String walletNumber,
    String currencyCode,
    BigDecimal ledgerBalance,
    BigDecimal availableBalance,
    String status
) {}
