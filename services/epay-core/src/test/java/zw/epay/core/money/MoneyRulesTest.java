package zw.epay.core.money;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class MoneyRulesTest {

    @Test
    void knowsMinorUnits() {
        assertEquals(2, MoneyRules.minorUnits("USD"));
        assertEquals(2, MoneyRules.minorUnits("ZWG"));
        assertEquals(0, MoneyRules.minorUnits("JPY"));
        assertEquals(3, MoneyRules.minorUnits("BHD"));
    }

    @Test
    void acceptsTrailingZerosBeyondMinorUnit() {
        assertDoesNotThrow(() -> MoneyRules.requirePositive(new BigDecimal("10.500000"), "USD"));
    }

    @Test
    void rejectsSubCentAmounts() {
        var e = assertThrows(IllegalArgumentException.class,
                () -> MoneyRules.requirePositive(new BigDecimal("10.001"), "USD"));
        assertEquals("AMOUNT_PRECISION_EXCEEDED", e.getMessage());
    }

    @Test
    void rejectsNonPositive() {
        assertThrows(IllegalArgumentException.class, () -> MoneyRules.requirePositive(BigDecimal.ZERO, "USD"));
        assertThrows(IllegalArgumentException.class, () -> MoneyRules.requirePositive(new BigDecimal("-1"), "USD"));
    }

    @Test
    void roundsHalfEven() {
        assertEquals(new BigDecimal("0.12"), MoneyRules.round(new BigDecimal("0.125"), "USD"));
        assertEquals(new BigDecimal("0.14"), MoneyRules.round(new BigDecimal("0.135"), "USD"));
    }

    @Test
    void rejectsUnknownCurrency() {
        assertThrows(IllegalArgumentException.class, () -> MoneyRules.minorUnits("XQQ"));
        assertThrows(IllegalArgumentException.class, () -> MoneyRules.minorUnits("US"));
    }
}
