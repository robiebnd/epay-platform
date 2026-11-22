package zw.epay.core.rails;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class SandboxBankRailTest {

    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-11-22T08:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advance(Duration d) { now = now.plus(d); }
    }

    private static OutboundRail.Instruction instruction(String ref, String amount) {
        return new OutboundRail.Instruction(ref, new BigDecimal(amount), "USD", "CBZ", "1234567890", "T Moyo", "test");
    }

    @Test
    void scenariosByCents() {
        var rail = new SandboxBankRail(new MutableClock());
        assertEquals(OutboundRail.Status.SUCCEEDED, rail.initiate(instruction("a", "100.00")).status());
        var failed = rail.initiate(instruction("b", "100.01"));
        assertEquals(OutboundRail.Status.FAILED, failed.status());
        assertEquals("ACCOUNT_CLOSED", failed.failureCode());
        assertEquals(OutboundRail.Status.UNKNOWN, rail.initiate(instruction("c", "100.02")).status());
        assertEquals(OutboundRail.Status.PENDING, rail.initiate(instruction("d", "100.04")).status());
    }

    @Test
    void unknownResolvesAfterSixtySeconds() {
        var clock = new MutableClock();
        var rail = new SandboxBankRail(clock);
        rail.initiate(instruction("r1", "20.02"));
        assertEquals(OutboundRail.Status.UNKNOWN, rail.query("r1").status());
        clock.advance(Duration.ofSeconds(61));
        assertEquals(OutboundRail.Status.SUCCEEDED, rail.query("r1").status());
    }

    @Test
    void initiateIsIdempotentOnReference() {
        var rail = new SandboxBankRail(new MutableClock());
        var first = rail.initiate(instruction("same", "10.00"));
        var second = rail.initiate(instruction("same", "10.00"));
        assertEquals(first.railReference(), second.railReference());
    }

    @Test
    void unknownReferenceIsReportedAsNotMoved() {
        var rail = new SandboxBankRail(new MutableClock());
        var r = rail.query("never-sent");
        assertEquals(OutboundRail.Status.FAILED, r.status());
        assertEquals("NOT_FOUND_AT_RAIL", r.failureCode());
    }
}
