package zw.epay.core.api;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record QrVoucherResponse(
    String voucherReference,
    BigDecimal amount,
    String currencyCode,
    String status,
    String qrPayload,
    OffsetDateTime expiresAt,
    OffsetDateTime claimedAt
) {}