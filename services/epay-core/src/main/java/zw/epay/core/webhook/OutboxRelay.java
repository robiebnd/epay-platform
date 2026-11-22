package zw.epay.core.webhook;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import zw.epay.core.domain.OutboxEvent;
import zw.epay.core.repository.OutboxEventRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Publishes transactional-outbox events to their handlers, at least once.
 *
 * <p>Due events are listed, then each is locked with {@code FOR UPDATE SKIP LOCKED} and handled in
 * its own transaction, so one failing event never blocks the rest and several instances can relay
 * in parallel. When a handler fails, its work is rolled back and the failed attempt is recorded in
 * a separate transaction, with exponential backoff. After {@code maxAttempts} the event is
 * dead-lettered (status FAILED) and stays visible for operations.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository outbox;
    private final List<OutboxEventHandler> handlers;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final int batchSize;
    private final int maxAttempts;

    @Autowired
    public OutboxRelay(OutboxEventRepository outbox,
                       List<OutboxEventHandler> handlers,
                       PlatformTransactionManager transactions,
                       @Value("${epay.outbox.batch-size:100}") int batchSize,
                       @Value("${epay.outbox.max-attempts:10}") int maxAttempts) {
        this(outbox, handlers, new TransactionTemplate(transactions), Clock.systemUTC(), batchSize, maxAttempts);
    }

    OutboxRelay(OutboxEventRepository outbox, List<OutboxEventHandler> handlers, TransactionTemplate tx,
                Clock clock, int batchSize, int maxAttempts) {
        this.outbox = outbox;
        this.handlers = handlers;
        this.tx = tx;
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
    }

    @Scheduled(fixedDelayString = "${epay.outbox.poll-ms:1000}")
    public void poll() {
        try {
            relayOnce();
        } catch (RuntimeException e) {
            log.error("Outbox relay poll failed", e);
        }
    }

    /** Relays one batch of due events and returns how many were published. */
    public int relayOnce() {
        List<UUID> due = tx.execute(status -> outbox.claimDue(now(), batchSize).stream()
                .map(OutboxEvent::getId).toList());
        int published = 0;
        for (UUID id : due == null ? List.<UUID>of() : due) {
            try {
                if (Boolean.TRUE.equals(tx.execute(status -> publish(id)))) {
                    published++;
                }
            } catch (RuntimeException failure) {
                recordFailure(id, failure);
            }
        }
        return published;
    }

    private boolean publish(UUID id) {
        OutboxEvent event = outbox.lockPending(id).orElse(null);
        if (event == null) {
            return false; // published or held by another relay instance
        }
        for (OutboxEventHandler handler : handlers) {
            if (handler.supports(event)) {
                handler.handle(event);
            }
        }
        event.markPublished(now());
        outbox.save(event);
        return true;
    }

    private void recordFailure(UUID id, RuntimeException cause) {
        tx.executeWithoutResult(status -> outbox.lockPending(id).ifPresent(event -> {
            long backoffSeconds = Math.min(3600, 5L << Math.min(event.getRetryCount(), 10));
            event.markAttemptFailed(cause.getClass().getSimpleName() + ": " + cause.getMessage(),
                    now().plus(Duration.ofSeconds(backoffSeconds)), maxAttempts);
            outbox.save(event);
            if (OutboxEvent.FAILED.equals(event.getStatus())) {
                log.error("Outbox event {} ({}) dead-lettered after {} attempts",
                        event.getId(), event.getEventType(), event.getRetryCount(), cause);
            } else {
                log.warn("Outbox event {} ({}) failed attempt {}: {}",
                        event.getId(), event.getEventType(), event.getRetryCount(), cause.toString());
            }
        }));
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }
}
