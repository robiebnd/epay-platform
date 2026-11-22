package zw.epay.core.webhook;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import zw.epay.core.domain.OutboxEvent;
import zw.epay.core.repository.OutboxEventRepository;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Runs the relay against PostgreSQL so the SKIP LOCKED claim queries are exercised for real. */
@SpringBootTest(properties = {"epay.outbox.poll-ms=3600000", "epay.webhooks.poll-ms=3600000"})
class OutboxRelayIntegrationTest {

    @Autowired OutboxRelay relay;
    @Autowired OutboxEventRepository outbox;

    @TestConfiguration
    static class FailingHandlerConfig {
        @Bean
        OutboxEventHandler alwaysFailingTestHandler() {
            return new OutboxEventHandler() {
                @Override public boolean supports(OutboxEvent event) { return "TEST_ALWAYS_FAILS".equals(event.getEventType()); }
                @Override public void handle(OutboxEvent event) { throw new IllegalStateException("BOOM"); }
            };
        }
    }

    @Test
    void publishesPendingEvent() {
        OutboxEvent event = outbox.saveAndFlush(new OutboxEvent("TEST", UUID.randomUUID(), "TEST_NO_HANDLER", "{}"));

        relay.relayOnce();

        OutboxEvent after = outbox.findById(event.getId()).orElseThrow();
        assertEquals(OutboxEvent.PUBLISHED, after.getStatus());
    }

    @Test
    void failedHandlerIsRetriedLaterNotLost() {
        OutboxEvent event = outbox.saveAndFlush(new OutboxEvent("TEST", UUID.randomUUID(), "TEST_ALWAYS_FAILS", "{}"));

        relay.relayOnce();

        OutboxEvent after = outbox.findById(event.getId()).orElseThrow();
        assertEquals(OutboxEvent.PENDING, after.getStatus());
        assertEquals(1, after.getRetryCount());
        assertNotNull(after.getNextAttemptAt(), "a failed event must be scheduled for retry");
        assertTrue(after.getLastError().contains("BOOM"));

        // Not due yet, so a second pass does not retry immediately.
        relay.relayOnce();
        assertEquals(1, outbox.findById(event.getId()).orElseThrow().getRetryCount());
    }
}
