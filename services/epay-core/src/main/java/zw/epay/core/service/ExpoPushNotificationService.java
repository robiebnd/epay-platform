package zw.epay.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Async;
import zw.epay.core.repository.ExpoPushTokenRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class ExpoPushNotificationService {
    private static final Logger log = LoggerFactory.getLogger(ExpoPushNotificationService.class);
    private static final URI EXPO_PUSH_URL = URI.create("https://exp.host/--/api/v2/push/send");
    private final ExpoPushTokenRepository tokens;
    private final ObjectMapper mapper;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();

    public ExpoPushNotificationService(ExpoPushTokenRepository tokens, ObjectMapper mapper) {
        this.tokens = tokens; this.mapper = mapper;
    }

    public void register(UUID userId, String token, String platform) {
        var existing = tokens.findByExpoPushToken(token);
        if (existing.isPresent()) existing.get().update(userId, platform);
        else tokens.save(new zw.epay.core.domain.ExpoPushToken(userId, token, platform));
    }

    @Async
    public void send(UUID userId, String title, String message, String category, String resourceType, UUID resourceId) {
        for (var token : tokens.findByUserId(userId)) {
            try {
                Map<String,Object> payload = new LinkedHashMap<>();
                payload.put("to", token.getExpoPushToken());
                payload.put("title", title);
                payload.put("body", message);
                payload.put("sound", "default");
                payload.put("priority", "high");
                payload.put("channelId", "epay-account-updates");
                payload.put("data", Map.of("category", category, "resourceType", resourceType == null ? "" : resourceType,
                        "resourceId", resourceId == null ? "" : resourceId.toString()));
                HttpRequest request = HttpRequest.newBuilder(EXPO_PUSH_URL)
                        .timeout(Duration.ofSeconds(6))
                        .header("Accept", "application/json")
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload))).build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() < 200 || response.statusCode() >= 300)
                    log.warn("Expo push delivery returned HTTP {}", response.statusCode());
            } catch (Exception e) {
                // Push delivery must never roll back a persisted in-app notification or a financial transaction.
                log.warn("Expo push delivery failed: {}", e.getMessage());
            }
        }
    }
}
