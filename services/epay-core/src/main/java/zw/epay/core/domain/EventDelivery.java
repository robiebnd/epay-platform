package zw.epay.core.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/** One attempt-tracked delivery of one event to one merchant endpoint. */
@Entity
@Table(name = "event_deliveries", schema = "epay_gateway")
public class EventDelivery {
    public static final String PENDING = "PENDING", DELIVERED = "DELIVERED", FAILED = "FAILED";

    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(name = "endpoint_id", nullable = false) private UUID endpointId;
    @Column(name = "event_id", nullable = false) private UUID eventId;
    @Column(name = "event_type", nullable = false) private String eventType;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb") private String payload;
    @Column(nullable = false) private String status;
    @Column(nullable = false) private int attempts;
    @Column(name = "max_attempts", nullable = false) private int maxAttempts;
    @Column(name = "next_attempt_at", nullable = false) private OffsetDateTime nextAttemptAt;
    @Column(name = "last_response_code") private Integer lastResponseCode;
    @Column(name = "last_error") private String lastError;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;
    @Column(name = "delivered_at") private OffsetDateTime deliveredAt;

    protected EventDelivery() {}

    public EventDelivery(UUID endpointId, UUID eventId, String eventType, String payload, int maxAttempts) {
        this.endpointId = endpointId;
        this.eventId = eventId;
        this.eventType = eventType;
        this.payload = payload;
        this.status = PENDING;
        this.maxAttempts = maxAttempts;
        this.nextAttemptAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    @PrePersist void prePersist() { createdAt = OffsetDateTime.now(ZoneOffset.UTC); }

    /** Leases the delivery to one dispatcher; if that dispatcher dies, it becomes due again. */
    public void lease(OffsetDateTime until) {
        nextAttemptAt = until;
    }

    public void recordSuccess(int responseCode, OffsetDateTime now) {
        attempts++;
        status = DELIVERED;
        lastResponseCode = responseCode;
        lastError = null;
        deliveredAt = now;
    }

    /** Exponential backoff: 1 min, 2, 4 ... capped at 24 h; FAILED after maxAttempts. */
    public void recordFailure(Integer responseCode, String error, OffsetDateTime now) {
        attempts++;
        lastResponseCode = responseCode;
        lastError = error == null ? null : error.substring(0, Math.min(error.length(), 1000));
        if (attempts >= maxAttempts) {
            status = FAILED;
            return;
        }
        long minutes = Math.min(24 * 60, 1L << Math.min(attempts - 1, 20));
        nextAttemptAt = now.plus(Duration.ofMinutes(minutes));
    }

    /** Schedules a failed or delivered event to be sent again (merchant-initiated replay). */
    public void replay(OffsetDateTime now) {
        status = PENDING;
        maxAttempts = attempts + Math.max(1, Math.min(maxAttempts, 12));
        nextAttemptAt = now;
    }

    public UUID getId() { return id; }
    public UUID getEndpointId() { return endpointId; }
    public UUID getEventId() { return eventId; }
    public String getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public String getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public OffsetDateTime getNextAttemptAt() { return nextAttemptAt; }
    public Integer getLastResponseCode() { return lastResponseCode; }
    public String getLastError() { return lastError; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getDeliveredAt() { return deliveredAt; }
}
