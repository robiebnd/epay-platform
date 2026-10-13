package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.CustomerNotification;
import zw.epay.core.repository.CustomerNotificationRepository;
import zw.epay.core.repository.UserRepository;
import java.util.List;
import java.util.UUID;

@Service
public class CustomerNotificationService {
    private final CustomerNotificationRepository notifications;
    private final UserRepository users;
    private final ExpoPushNotificationService push;

    public CustomerNotificationService(CustomerNotificationRepository notifications, UserRepository users) {
        this(notifications, users, null);
    }

    @Autowired
    public CustomerNotificationService(CustomerNotificationRepository notifications, UserRepository users,
            ExpoPushNotificationService push) {
        this.notifications = notifications;
        this.users = users;
        this.push = push;
    }

    @Transactional(readOnly = true)
    public List<CustomerNotification> list(String userNumber) {
        UUID userId = user(userNumber);
        return notifications.findTop100ByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public long unreadCount(String userNumber) {
        return notifications.countByUserIdAndReadAtIsNull(user(userNumber));
    }

    @Transactional
    public CustomerNotification markRead(String userNumber, UUID id) {
        CustomerNotification notification = notifications.findByIdAndUserId(id, user(userNumber))
                .orElseThrow(() -> new IllegalArgumentException("NOTIFICATION_NOT_FOUND"));
        notification.markRead();
        return notification;
    }

    @Transactional
    public int markAllRead(String userNumber) {
        List<CustomerNotification> items = notifications.findTop100ByUserIdOrderByCreatedAtDesc(user(userNumber));
        int changed = 0;
        for (CustomerNotification item : items) {
            if (!item.isRead()) { item.markRead(); changed++; }
        }
        return changed;
    }

    @Transactional
    public void createForUser(UUID userId, String title, String message, String category,
            String resourceType, UUID resourceId) {
        notifications.save(new CustomerNotification(userId, title, message, category, resourceType, resourceId));
        if (push != null) push.send(userId, title, message, category, resourceType, resourceId);
    }

    @Transactional
    public void registerPushToken(String userNumber, String token, String platform) {
        if (token == null || !(token.startsWith("ExponentPushToken[") || token.startsWith("ExpoPushToken[")) || token.length() > 255)
            throw new IllegalArgumentException("VALID_EXPO_PUSH_TOKEN_REQUIRED");
        String normalizedPlatform = platform == null ? "" : platform.trim().toLowerCase();
        if (!normalizedPlatform.equals("android") && !normalizedPlatform.equals("ios"))
            throw new IllegalArgumentException("UNSUPPORTED_PUSH_PLATFORM");
        if (push == null) throw new IllegalStateException("PUSH_NOT_CONFIGURED");
        push.register(user(userNumber), token, normalizedPlatform);
    }

    private UUID user(String userNumber) {
        return users.findByUserNumber(userNumber)
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND")).getId();
    }
}
