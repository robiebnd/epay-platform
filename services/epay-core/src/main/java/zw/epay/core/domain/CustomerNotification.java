package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "notifications", schema = "epay_notification")
public class CustomerNotification {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(nullable = false, length = 120)
    private String title;
    @Column(nullable = false, length = 500)
    private String message;
    @Column(nullable = false, length = 40)
    private String category;
    @Column(name = "resource_type", length = 40)
    private String resourceType;
    @Column(name = "resource_id")
    private UUID resourceId;
    @Column(name = "read_at")
    private OffsetDateTime readAt;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected CustomerNotification() {}

    public CustomerNotification(UUID userId, String title, String message, String category,
            String resourceType, UUID resourceId) {
        this.userId = userId;
        this.title = title;
        this.message = message;
        this.category = category;
        this.resourceType = resourceType;
        this.resourceId = resourceId;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public void markRead() {
        if (readAt == null) readAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public String getCategory() { return category; }
    public String getResourceType() { return resourceType; }
    public UUID getResourceId() { return resourceId; }
    public OffsetDateTime getReadAt() { return readAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public boolean isRead() { return readAt != null; }
}
