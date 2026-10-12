package zw.epay.core.api;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record AgentWithdrawalResponse(
    String withdrawalReference,
    BigDecimal amount,
    String currencyCode,
    String status,
    OffsetDateTime createdAt,
    OffsetDateTime expiresAt
) {}
