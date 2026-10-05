package zw.epay.core.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class WalletBalanceInvariantTest {

    @Test
    void creditIncreasesLedgerAndAvailableBySameAmount() {
        WalletBalance balance = new WalletBalance(UUID.randomUUID());

        balance.credit(new BigDecimal("100.00"));

        assertEquals(new BigDecimal("100.00"), balance.getLedgerBalance());
        assertEquals(new BigDecimal("100.00"), balance.getAvailableBalance());
    }

    @Test
    void debitCannotOverspendAvailableBalance() {
        WalletBalance balance = new WalletBalance(UUID.randomUUID());
        balance.credit(new BigDecimal("100.00"));

        balance.debit(new BigDecimal("40.00"));

        assertEquals(new BigDecimal("60.00"), balance.getLedgerBalance());
        assertEquals(new BigDecimal("60.00"), balance.getAvailableBalance());
        assertThrows(
                IllegalStateException.class,
                () -> balance.debit(new BigDecimal("60.01"))
        );
    }

    @Test
    void debitAndCreditPreserveAvailableLedgerEquality() {
        WalletBalance balance = new WalletBalance(UUID.randomUUID());

        balance.credit(new BigDecimal("250.00"));
        balance.debit(new BigDecimal("75.50"));
        balance.credit(new BigDecimal("10.25"));

        assertEquals(balance.getLedgerBalance(), balance.getAvailableBalance());
        assertEquals(new BigDecimal("184.75"), balance.getAvailableBalance());
    }
}
