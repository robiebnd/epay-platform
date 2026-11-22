package zw.epay.core.webhook;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import zw.epay.core.config.SecretBox;
import zw.epay.core.domain.EventDelivery;
import zw.epay.core.domain.WebhookEndpoint;
import zw.epay.core.repository.EventDeliveryRepository;
import zw.epay.core.repository.WebhookEndpointRepository;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Sends due webhook deliveries.
 *
 * <p>A delivery is leased in a short transaction (so several dispatchers never send the same one
 * at once), sent with no database transaction or lock held during network I/O, and the outcome is
 * recorded in a second transaction. Any 2xx response counts as delivered. Redirects are not
 * followed, timeouts are short, and the destination is re-checked against the SSRF policy right
 * before sending.
 */
@Component
public class WebhookDispatcher {

    private static final Logger log = LoggerFactory.getLogger(WebhookDispatcher.class);
    private static final Duration LEASE = Duration.ofMinutes(2);

    private final EventDeliveryRepository deliveries;
    private final WebhookEndpointRepository endpoints;
    private final SecretBox secrets;
    private final WebhookUrlPolicy urls;
    private final TransactionTemplate tx;
    private final HttpClient http;
    private final Clock clock;
    private final int batchSize;

    @Autowired
    public WebhookDispatcher(EventDeliveryRepository deliveries, WebhookEndpointRepository endpoints,
                             SecretBox secrets, WebhookUrlPolicy urls, PlatformTransactionManager transactions,
                             @Value("${epay.webhooks.batch-size:50}") int batchSize) {
        this(deliveries, endpoints, secrets, urls, new TransactionTemplate(transactions),
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build(),
                Clock.systemUTC(), batchSize);
    }

    WebhookDispatcher(EventDeliveryRepository deliveries, WebhookEndpointRepository endpoints, SecretBox secrets,
                      WebhookUrlPolicy urls, TransactionTemplate tx, HttpClient http, Clock clock, int batchSize) {
        this.deliveries = deliveries;
        this.endpoints = endpoints;
        this.secrets = secrets;
        this.urls = urls;
        this.tx = tx;
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.http = http;
        this.clock = clock;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${epay.webhooks.poll-ms:2000}")
    public void poll() {
        try {
            dispatchOnce();
        } catch (RuntimeException e) {
            log.error("Webhook dispatch poll failed", e);
        }
    }

    /** Sends one batch of due deliveries; returns how many were delivered. */
    public int dispatchOnce() {
        List<UUID> due = tx.execute(status -> deliveries.claimDue(now(), batchSize).stream()
                .map(EventDelivery::getId).toList());
        int delivered = 0;
        for (UUID id : due == null ? List.<UUID>of() : due) {
            if (send(id)) {
                delivered++;
            }
        }
        return delivered;
    }

    private boolean send(UUID deliveryId) {
        Attempt attempt = tx.execute(status -> deliveries.lockDue(deliveryId, now()).map(d -> {
            WebhookEndpoint endpoint = endpoints.findById(d.getEndpointId()).orElse(null);
            d.lease(now().plus(LEASE));
            deliveries.save(d);
            if (endpoint == null || !WebhookEndpoint.ACTIVE.equals(endpoint.getStatus())) {
                return new Attempt(d.getId(), null, null, d.getPayload(), "ENDPOINT_DISABLED");
            }
            return new Attempt(d.getId(), endpoint.getUrl(), secrets.decrypt(endpoint.getSecretCiphertext()),
                    d.getPayload(), null);
        }).orElse(null));
        if (attempt == null) {
            return false; // taken by another dispatcher or no longer due
        }

        Integer code = null;
        String error = attempt.skipReason();
        if (error == null) {
            try {
                URI target = urls.requireDeliverable(attempt.url());
                long t = now().toEpochSecond();
                HttpRequest request = HttpRequest.newBuilder(target)
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .header("User-Agent", "e-Pay-Webhooks/1.0")
                        .header(WebhookSigner.HEADER, WebhookSigner.header(attempt.secret(), t, attempt.body()))
                        .POST(HttpRequest.BodyPublishers.ofString(attempt.body()))
                        .build();
                HttpResponse<Void> response = http.send(request, HttpResponse.BodyHandlers.discarding());
                code = response.statusCode();
                if (code < 200 || code > 299) {
                    error = "HTTP " + code;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                error = "INTERRUPTED";
            } catch (Exception e) {
                error = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
            }
        }

        final Integer responseCode = code;
        final String failure = error;
        tx.executeWithoutResult(status -> deliveries.findById(attempt.deliveryId()).ifPresent(d -> {
            if (failure == null) {
                d.recordSuccess(responseCode, now());
            } else {
                d.recordFailure(responseCode, failure, now());
            }
            deliveries.save(d);
        }));
        return failure == null;
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    private record Attempt(UUID deliveryId, String url, String secret, String body, String skipReason) {}
}
