package zw.epay.core.webhook;

import org.junit.jupiter.api.Test;
import zw.epay.core.domain.EventDelivery;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EventDeliveryTest {

    @Test
    void backsOffExponentiallyThenFails() {
        EventDelivery d = new EventDelivery(UUID.randomUUID(), UUID.randomUUID(), "payment.succeeded", "{}", 3);
        OffsetDateTime now = OffsetDateTime.of(2026, 11, 22, 8, 0, 0, 0, ZoneOffset.UTC);

        d.recordFailure(500, "HTTP 500", now);
        assertEquals(EventDelivery.PENDING, d.getStatus());
        assertEquals(now.plusMinutes(1), d.getNextAttemptAt());

        d.recordFailure(503, "HTTP 503", now);
        assertEquals(now.plusMinutes(2), d.getNextAttemptAt());

        d.recordFailure(null, "timeout", now);
        assertEquals(EventDelivery.FAILED, d.getStatus());
        assertEquals(3, d.getAttempts());
    }

    @Test
    void replayMakesAFailedDeliveryDueAgain() {
        EventDelivery d = new EventDelivery(UUID.randomUUID(), UUID.randomUUID(), "payment.succeeded", "{}", 1);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        d.recordFailure(500, "HTTP 500", now);
        assertEquals(EventDelivery.FAILED, d.getStatus());

        d.replay(now);

        assertEquals(EventDelivery.PENDING, d.getStatus());
        assertEquals(now, d.getNextAttemptAt());
    }
}
