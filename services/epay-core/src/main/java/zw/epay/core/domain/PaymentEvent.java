package zw.epay.core.domain;
import jakarta.persistence.*; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="payment_events",schema="epay_gateway")
public class PaymentEvent {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="checkout_session_id",nullable=false) private UUID checkoutSessionId;
 @Column(name="event_reference",nullable=false,unique=true) private String eventReference;
 @Column(name="event_type",nullable=false) private String eventType;
 @Column(nullable=false) private String status;
 @Column(nullable=false,columnDefinition="jsonb") private String payload;
 @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
 protected PaymentEvent(){}
 public PaymentEvent(UUID checkout,String ref,String type,String status,String payload){checkoutSessionId=checkout;eventReference=ref;eventType=type;this.status=status;this.payload=payload;}
 @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public UUID getCheckoutSessionId(){return checkoutSessionId;} public String getEventReference(){return eventReference;} public String getEventType(){return eventType;} public String getStatus(){return status;} public String getPayload(){return payload;}
}