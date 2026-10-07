package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.FeeQuoteResponse;
import zw.epay.core.domain.FeePolicy;
import zw.epay.core.repository.FeePolicyRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Service
public class FeeService {
    private static final int MONEY_SCALE = 6;

    private final FeePolicyRepository policies;

    public FeeService(FeePolicyRepository policies) {
        this.policies = policies;
    }

    @Transactional(readOnly = true)
    public FeeQuoteResponse quote(
            BigDecimal amount,
            String currencyCode,
            String channel,
            String paymentMethod) {

        validate(amount, currencyCode, channel, paymentMethod);

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        FeePolicy policy = policies.findActive(channel, paymentMethod, currencyCode, now)
                .orElseThrow(() -> new IllegalArgumentException("FEE_POLICY_NOT_FOUND"));

        BigDecimal percentageFee = amount
                .multiply(policy.getPercentageRate())
                .divide(BigDecimal.valueOf(100), MONEY_SCALE, RoundingMode.HALF_UP);

        BigDecimal fee = percentageFee.add(policy.getFixedFee());
        if (fee.compareTo(policy.getMinimumFee()) < 0) fee = policy.getMinimumFee();
        if (policy.getMaximumFee() != null && fee.compareTo(policy.getMaximumFee()) > 0) {
            fee = policy.getMaximumFee();
        }

        fee = money(fee);
        BigDecimal tax = money(fee.multiply(policy.getTaxRate())
                .divide(BigDecimal.valueOf(100), MONEY_SCALE, RoundingMode.HALF_UP));
        BigDecimal total = money(amount.add(fee).add(tax));

        return new FeeQuoteResponse(
                money(amount),
                fee,
                tax,
                total,
                currencyCode,
                channel,
                paymentMethod,
                policy.getCode());
    }

    private void validate(BigDecimal amount, String currencyCode, String channel, String paymentMethod) {
        if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("INVALID_AMOUNT");
        if (amount.scale() > MONEY_SCALE) throw new IllegalArgumentException("AMOUNT_SCALE_EXCEEDED");
        if (currencyCode == null || currencyCode.length() != 3) throw new IllegalArgumentException("INVALID_CURRENCY");
        if (channel == null || channel.isBlank()) throw new IllegalArgumentException("CHANNEL_REQUIRED");
        if (paymentMethod == null || paymentMethod.isBlank()) throw new IllegalArgumentException("PAYMENT_METHOD_REQUIRED");
    }

    private BigDecimal money(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}
