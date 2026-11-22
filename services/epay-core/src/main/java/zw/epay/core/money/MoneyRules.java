package zw.epay.core.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Locale;
import java.util.Map;

/**
 * Currency precision rules for every monetary amount the platform accepts or posts.
 *
 * <p>Precision comes from ISO 4217 (via {@link Currency}), with explicit entries for currencies the
 * JDK may not know yet (ZWG, introduced in 2024). An amount may never carry more decimal places
 * than its currency's minor unit, and calculated amounts (fees, tax, FX) are rounded to the minor
 * unit with banker's rounding (HALF_EVEN) so rounding errors do not accumulate in one direction.
 */
public final class MoneyRules {

    public static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;

    private static final Map<String, Integer> OVERRIDES = Map.of(
            "ZWG", 2,
            "ZIG", 2);

    private MoneyRules() {
    }

    /** Number of decimal places for the currency (USD = 2, ZWG = 2, JPY = 0). */
    public static int minorUnits(String currencyCode) {
        String code = normalise(currencyCode);
        Integer override = OVERRIDES.get(code);
        if (override != null) {
            return override;
        }
        try {
            int digits = Currency.getInstance(code).getDefaultFractionDigits();
            if (digits < 0) {
                throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
            }
            return digits;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
        }
    }

    /** Rejects null, zero, negative or over-precise amounts. Returns the amount unchanged. */
    public static BigDecimal requirePositive(BigDecimal amount, String currencyCode) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("INVALID_AMOUNT");
        }
        requirePrecision(amount, currencyCode);
        return amount;
    }

    /** Rejects amounts with more decimal places than the currency allows (1.001 USD is invalid). */
    public static void requirePrecision(BigDecimal amount, String currencyCode) {
        if (amount == null) {
            throw new IllegalArgumentException("INVALID_AMOUNT");
        }
        if (amount.stripTrailingZeros().scale() > minorUnits(currencyCode)) {
            throw new IllegalArgumentException("AMOUNT_PRECISION_EXCEEDED");
        }
    }

    /** Rounds a calculated amount to the currency's minor unit with HALF_EVEN. */
    public static BigDecimal round(BigDecimal amount, String currencyCode) {
        if (amount == null) {
            throw new IllegalArgumentException("INVALID_AMOUNT");
        }
        return amount.setScale(minorUnits(currencyCode), ROUNDING);
    }

    private static String normalise(String currencyCode) {
        if (currencyCode == null || currencyCode.length() != 3) {
            throw new IllegalArgumentException("INVALID_CURRENCY");
        }
        return currencyCode.toUpperCase(Locale.ROOT);
    }
}
