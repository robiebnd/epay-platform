package zw.epay.core.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;

@Service
public class TransferLimitService {
    private final BigDecimal perTransaction;
    private final BigDecimal daily;

    public TransferLimitService(
        @Value("${epay.limits.transfer.per-transaction:5000}") BigDecimal perTransaction,
        @Value("${epay.limits.transfer.daily:10000}") BigDecimal daily
    ) {
        this.perTransaction = perTransaction;
        this.daily = daily;
    }

    public void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("INVALID_AMOUNT");
        }
        if (amount.compareTo(perTransaction) > 0) {
            throw new IllegalArgumentException("TRANSFER_LIMIT_EXCEEDED");
        }
    }

    public void validateDaily(BigDecimal alreadySentToday, BigDecimal amount) {
        BigDecimal projected = alreadySentToday.add(amount);
        if (projected.compareTo(daily) > 0) {
            throw new IllegalArgumentException("DAILY_TRANSFER_LIMIT_EXCEEDED");
        }
    }

    public BigDecimal getPerTransaction() { return perTransaction; }
    public BigDecimal getDaily() { return daily; }
}
