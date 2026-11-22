package zw.epay.core.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * An event written in the same database transaction as the state change it describes
 * (transactional outbox). The relay publishes it afterwards, at least once.
 */
@Entity
@Table(name = "outbox_events", schema = "epay_audit")
public class OutboxEvent {
    public static final String PENDING = "PENDING", PUBLISHED = "PUBLISHED", FAILED = "FAILED";

    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(name = "aggregate_type", nullable = false) private String aggregateType;
    @Column(name = "aggregate_id", nullable = false) private UUID aggregateId;
    @Column(name = "event_type", nullable = false) private String eventType;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb") private String payload;
    @Column(nullable = false) private String status;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;
    @Column(name = "published_at") private OffsetDateTime publishedAt;
    @Column(name = "retry_count", nullable = false) private int retryCount;
    @Column(name = "next_attempt_at") private OffsetDateTime nextAttemptAt;
    @Column(name = "last_error") private String lastError;

    protected OutboxEvent() {}

    public OutboxEvent(String aggregateType, UUID aggregateId, String eventType, String payload) {
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.payload = payload;
        this.status = PENDING;
    }

    @PrePersist void prePersist() { createdAt = OffsetDateTime.now(ZoneOffset.UTC); }

    public void markPublished(OffsetDateTime now) {
        status = PUBLISHED;
        publishedAt = now;
        lastError = null;
        nextAttemptAt = null;
    }

    /** Records a failed attempt; dead-letters after {@code maxAttempts}. */
    public void markAttemptFailed(String error, OffsetDateTime nextAttempt, int maxAttempts) {
        retryCount++;
        lastError = error == null ? null : error.substring(0, Math.min(error.length(), 2000));
        if (retryCount >= maxAttempts) {
            status = FAILED;
            nextAttemptAt = null;
        } else {
            nextAttemptAt = nextAttempt;
        }
    }

    public UUID getId() { return id; }
    public String getAggregateType() { return aggregateType; }
    public UUID getAggregateId() { return aggregateId; }
    public String getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public String getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public int getRetryCount() { return retryCount; }
    public OffsetDateTime getNextAttemptAt() { return nextAttemptAt; }
    public String getLastError() { return lastError; }
}
