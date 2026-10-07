package zw.epay.core.domain;
import jakarta.persistence.*; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="webhook_deliveries",schema="epay_gateway")
public class WebhookDelivery {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="checkout_session_id",nullable=false) private UUID checkoutSessionId;
 @Column(name="event_type",nullable=false) private String eventType; @Column(nullable=false,length=500) private String endpoint;
 @Column(nullable=false,columnDefinition="jsonb") private String payload; @Column(nullable=false) private String status;
 @Column(nullable=false) private int attempts; @Column(name="last_attempt_at") private OffsetDateTime lastAttemptAt; @Column(name="delivered_at") private OffsetDateTime deliveredAt;
 @Column(name="created_at",nullable=false) private OffsetDateTime createdAt; @Column(name="max_attempts",nullable=false) private int maxAttempts=8; @Column(name="next_attempt_at") private OffsetDateTime nextAttemptAt;
 @Column(name="response_code") private Integer responseCode; @Column(name="response_body") private String responseBody;
 protected WebhookDelivery(){}
 public WebhookDelivery(UUID checkoutId,String type,String endpoint,String payload){this.checkoutSessionId=checkoutId;this.eventType=type;this.endpoint=endpoint;this.payload=payload;this.status="PENDING";this.nextAttemptAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public UUID getCheckoutSessionId(){return checkoutSessionId;} public String getEventType(){return eventType;} public String getEndpoint(){return endpoint;} public String getPayload(){return payload;} public String getStatus(){return status;} public int getAttempts(){return attempts;} public int getMaxAttempts(){return maxAttempts;} public OffsetDateTime getNextAttemptAt(){return nextAttemptAt;} public Integer getResponseCode(){return responseCode;}
 public void record(int code,String body,boolean success){attempts++;lastAttemptAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);responseCode=code;responseBody=body;if(success){status="DELIVERED";deliveredAt=lastAttemptAt;nextAttemptAt=null;}else if(attempts>=maxAttempts){status="FAILED";nextAttemptAt=null;}else{status="PENDING";nextAttemptAt=lastAttemptAt.plusMinutes(Math.min(60L,1L << Math.min(6,attempts-1)));}}
}