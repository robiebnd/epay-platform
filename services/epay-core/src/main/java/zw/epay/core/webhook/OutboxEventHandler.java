package zw.epay.core.webhook;

import zw.epay.core.domain.OutboxEvent;

/**
 * Consumes outbox events. Handlers run inside the relay's transaction for that event and must be
 * idempotent: an event can be delivered more than once (at-least-once), for example after a crash
 * between handling and marking it published.
 */
public interface OutboxEventHandler {
    boolean supports(OutboxEvent event);

    void handle(OutboxEvent event);
}
