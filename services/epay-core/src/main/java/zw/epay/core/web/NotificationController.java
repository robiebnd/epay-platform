package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.domain.CustomerNotification;
import zw.epay.core.api.ExpoPushTokenRequest;
import zw.epay.core.service.CustomerNotificationService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final CustomerNotificationService service;

    public NotificationController(CustomerNotificationService service) { this.service = service; }

    @GetMapping
    public InboxResponse list(Authentication auth) {
        List<Item> items = service.list(auth.getName()).stream().map(Item::from).toList();
        return new InboxResponse(items, service.unreadCount(auth.getName()));
    }

    @PostMapping("/device")
    public DeviceRegistrationResponse registerDevice(@RequestBody ExpoPushTokenRequest request, Authentication auth) {
        service.registerPushToken(auth.getName(), request.expoPushToken(), request.platform());
        return new DeviceRegistrationResponse(true);
    }

    @PostMapping("/{id}/read")
    public Item markRead(@PathVariable UUID id, Authentication auth) {
        return Item.from(service.markRead(auth.getName(), id));
    }

    @PostMapping("/read-all")
    public ReadAllResponse markAllRead(Authentication auth) {
        return new ReadAllResponse(service.markAllRead(auth.getName()));
    }

    public record InboxResponse(List<Item> items, long unreadCount) {}
    public record ReadAllResponse(int updatedCount) {}
    public record DeviceRegistrationResponse(boolean registered) {}
    public record Item(UUID id, String title, String message, String category, String resourceType,
            UUID resourceId, boolean read, OffsetDateTime readAt, OffsetDateTime createdAt) {
        static Item from(CustomerNotification n) {
            return new Item(n.getId(), n.getTitle(), n.getMessage(), n.getCategory(),
                    n.getResourceType(), n.getResourceId(), n.isRead(), n.getReadAt(), n.getCreatedAt());
        }
    }
}
