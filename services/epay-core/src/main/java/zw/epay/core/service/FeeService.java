package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.FeeQuoteResponse;
import zw.epay.core.domain.FeePolicy;
import zw.epay.core.repository.FeePolicyRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import zw.epay.core.money.MoneyRules;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Service
public class FeeService {
    private static final int INTERMEDIATE_SCALE = 10;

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

        // Intermediate maths keeps full precision; only the final fee and tax are rounded, once,
        // to the currency's minor unit with banker's rounding.
        BigDecimal percentageFee = amount
                .multiply(policy.getPercentageRate())
                .divide(BigDecimal.valueOf(100), INTERMEDIATE_SCALE, RoundingMode.HALF_EVEN);

        BigDecimal fee = percentageFee.add(policy.getFixedFee());
        if (fee.compareTo(policy.getMinimumFee()) < 0) fee = policy.getMinimumFee();
        if (policy.getMaximumFee() != null && fee.compareTo(policy.getMaximumFee()) > 0) {
            fee = policy.getMaximumFee();
        }

        fee = MoneyRules.round(fee, currencyCode);
        BigDecimal tax = MoneyRules.round(fee.multiply(policy.getTaxRate())
                .divide(BigDecimal.valueOf(100), INTERMEDIATE_SCALE, RoundingMode.HALF_EVEN), currencyCode);
        BigDecimal roundedAmount = MoneyRules.round(amount, currencyCode);
        BigDecimal total = roundedAmount.add(fee).add(tax);

        return new FeeQuoteResponse(
                roundedAmount,
                fee,
                tax,
                total,
                currencyCode,
                channel,
                paymentMethod,
                policy.getCode());
    }

    private void validate(BigDecimal amount, String currencyCode, String channel, String paymentMethod) {
        if (currencyCode == null || currencyCode.length() != 3) throw new IllegalArgumentException("INVALID_CURRENCY");
        MoneyRules.requirePositive(amount, currencyCode);
        if (channel == null || channel.isBlank()) throw new IllegalArgumentException("CHANNEL_REQUIRED");
        if (paymentMethod == null || paymentMethod.isBlank()) throw new IllegalArgumentException("PAYMENT_METHOD_REQUIRED");
    }
}
