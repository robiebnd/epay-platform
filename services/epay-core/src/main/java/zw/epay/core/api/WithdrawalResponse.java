package zw.epay.core.api;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record WithdrawalResponse(
    String withdrawalReference,
    BigDecimal amount,
    String currencyCode,
    String status,
    String qrPayload,
    OffsetDateTime createdAt,
    OffsetDateTime expiresAt,
    OffsetDateTime completedAt
) {}
