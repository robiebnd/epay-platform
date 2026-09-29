package zw.epay.core.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="outbox_events",schema="epay_audit")
public class OutboxEvent {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="aggregate_type",nullable=false) private String aggregateType;
    @Column(name="aggregate_id",nullable=false) private UUID aggregateId;
    @Column(name="event_type",nullable=false) private String eventType;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable=false,columnDefinition="jsonb") private String payload;
    @Column(nullable=false) private String status;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="retry_count",nullable=false) private int retryCount;
    protected OutboxEvent(){}
    public OutboxEvent(String aggregateType,UUID aggregateId,String eventType,String payload){
        this.aggregateType=aggregateType;this.aggregateId=aggregateId;this.eventType=eventType;this.payload=payload;this.status="PENDING";
    }
    @PrePersist void prePersist(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
}
