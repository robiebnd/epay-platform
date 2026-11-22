package zw.epay.core.ledger;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JournalHasherTest {

    private static final List<JournalHasher.Line> LINES = List.of(
            new JournalHasher.Line("a", "DEBIT", new BigDecimal("10.000000"), "USD"),
            new JournalHasher.Line("b", "CREDIT", new BigDecimal("10.00"), "USD"));

    @Test
    void hashIsIndependentOfLineOrderAndTrailingZeros() {
        String h1 = JournalHasher.contentHash("j", "JRN-1", "t", "PAYMENT", "2026-11-22T06:00:00.000000Z", LINES);
        String h2 = JournalHasher.contentHash("j", "JRN-1", "t", "PAYMENT", "2026-11-22T06:00:00.000000Z",
                List.of(new JournalHasher.Line("b", "CREDIT", new BigDecimal("10"), "USD"),
                        new JournalHasher.Line("a", "DEBIT", new BigDecimal("10.0"), "USD")));
        assertEquals(h1, h2);
    }

    @Test
    void anyChangeChangesTheHash() {
        String base = JournalHasher.contentHash("j", "JRN-1", "t", "PAYMENT", "2026-11-22T06:00:00.000000Z", LINES);
        String amount = JournalHasher.contentHash("j", "JRN-1", "t", "PAYMENT", "2026-11-22T06:00:00.000000Z",
                List.of(new JournalHasher.Line("a", "DEBIT", new BigDecimal("10.01"), "USD"),
                        new JournalHasher.Line("b", "CREDIT", new BigDecimal("10.01"), "USD")));
        String account = JournalHasher.contentHash("j", "JRN-1", "t", "PAYMENT", "2026-11-22T06:00:00.000000Z",
                List.of(new JournalHasher.Line("a", "DEBIT", new BigDecimal("10"), "USD"),
                        new JournalHasher.Line("c", "CREDIT", new BigDecimal("10"), "USD")));
        assertNotEquals(base, amount);
        assertNotEquals(base, account);
    }

    @Test
    void sealChainsToPrevious() {
        String content = JournalHasher.contentHash("j", "JRN-1", "t", "PAYMENT", "x", LINES);
        assertNotEquals(JournalHasher.sealHash(JournalHasher.GENESIS, content),
                JournalHasher.sealHash("f".repeat(64), content));
        assertEquals(64, JournalHasher.sealHash(JournalHasher.GENESIS, content).length());
    }
}
