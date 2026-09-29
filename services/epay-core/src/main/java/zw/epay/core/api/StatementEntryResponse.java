package zw.epay.core.api;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record StatementEntryResponse(
    String transactionNumber,
    String transactionType,
    String status,
    String direction,
    BigDecimal amount,
    String currencyCode,
    String reference,
    String description,
    OffsetDateTime createdAt
) {}
