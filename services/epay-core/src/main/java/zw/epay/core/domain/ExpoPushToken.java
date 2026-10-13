package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "expo_push_tokens", schema = "epay_notification")
public class ExpoPushToken {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "expo_push_token", nullable = false, unique = true, length = 255)
    private String expoPushToken;
    @Column(nullable = false, length = 20)
    private String platform;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ExpoPushToken() {}
    public ExpoPushToken(UUID userId, String token, String platform) {
        this.userId = userId; this.expoPushToken = token; this.platform = platform;
    }
    public void update(UUID userId, String platform) {
        this.userId = userId; this.platform = platform; this.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }
    @PrePersist void onCreate() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }
    public UUID getUserId() { return userId; }
    public String getExpoPushToken() { return expoPushToken; }
}
