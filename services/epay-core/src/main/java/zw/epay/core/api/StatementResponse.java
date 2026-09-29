package zw.epay.core.api;

import java.math.BigDecimal;
import java.util.List;

public record StatementResponse(
    String currencyCode,
    BigDecimal ledgerBalance,
    BigDecimal availableBalance,
    List<StatementEntryResponse> entries,
    boolean hasNext
) {}
