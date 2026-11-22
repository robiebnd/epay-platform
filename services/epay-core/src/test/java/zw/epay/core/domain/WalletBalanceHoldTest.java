package zw.epay.core.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class WalletBalanceHoldTest {

    private static BigDecimal d(String v) { return new BigDecimal(v); }

    @Test
    void holdReservesWithoutChangingLedger() {
        WalletBalance b = new WalletBalance(UUID.randomUUID());
        b.credit(d("100.00"));
        b.hold(d("80.00"));
        assertEquals(0, d("100.00").compareTo(b.getLedgerBalance()));
        assertEquals(0, d("20.00").compareTo(b.getAvailableBalance()));
        assertEquals(0, d("80.00").compareTo(b.getHeldBalance()));
        assertThrows(IllegalStateException.class, () -> b.debit(d("20.01")), "held funds cannot be spent twice");
    }

    @Test
    void captureSpendsHeldFunds() {
        WalletBalance b = new WalletBalance(UUID.randomUUID());
        b.credit(d("100.00"));
        b.hold(d("80.00"));
        b.captureHold(d("80.00"));
        assertEquals(0, d("20.00").compareTo(b.getLedgerBalance()));
        assertEquals(0, d("20.00").compareTo(b.getAvailableBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(b.getHeldBalance()));
    }

    @Test
    void releaseRestoresAvailable() {
        WalletBalance b = new WalletBalance(UUID.randomUUID());
        b.credit(d("100.00"));
        b.hold(d("80.00"));
        b.releaseHold(d("80.00"));
        assertEquals(0, d("100.00").compareTo(b.getAvailableBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(b.getHeldBalance()));
    }

    @Test
    void cannotHoldMoreThanAvailableOrReleaseMoreThanHeld() {
        WalletBalance b = new WalletBalance(UUID.randomUUID());
        b.credit(d("10.00"));
        assertThrows(IllegalStateException.class, () -> b.hold(d("10.01")));
        b.hold(d("5.00"));
        assertThrows(IllegalStateException.class, () -> b.releaseHold(d("5.01")));
        assertThrows(IllegalStateException.class, () -> b.captureHold(d("5.01")));
    }
}
