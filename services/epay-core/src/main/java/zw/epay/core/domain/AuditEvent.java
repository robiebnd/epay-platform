package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="events",schema="epay_audit")
public class AuditEvent {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="event_id",nullable=false,unique=true) private UUID eventId;
    @Column(name="actor_type",nullable=false) private String actorType;
    @Column(name="actor_id") private UUID actorId;
    @Column(nullable=false) private String action;
    @Column(name="resource_type",nullable=false) private String resourceType;
    @Column(name="resource_id") private UUID resourceId;
    @Column(name="correlation_id") private UUID correlationId;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    protected AuditEvent(){}
    public AuditEvent(String actorType,UUID actorId,String action,String resourceType,UUID resourceId,UUID correlationId){
        this.eventId=UUID.randomUUID();this.actorType=actorType;this.actorId=actorId;this.action=action;this.resourceType=resourceType;this.resourceId=resourceId;this.correlationId=correlationId;
    }
    @PrePersist void prePersist(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
    public UUID getId(){return id;} public UUID getEventId(){return eventId;}
}
