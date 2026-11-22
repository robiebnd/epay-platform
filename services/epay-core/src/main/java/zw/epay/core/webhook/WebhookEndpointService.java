package zw.epay.core.webhook;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.config.SecretBox;
import zw.epay.core.domain.EventDelivery;
import zw.epay.core.domain.Merchant;
import zw.epay.core.domain.WebhookEndpoint;
import zw.epay.core.repository.EventDeliveryRepository;
import zw.epay.core.repository.MerchantRepository;
import zw.epay.core.repository.WebhookEndpointRepository;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/** Merchant-owned webhook endpoint management. Every operation checks merchant ownership. */
@Service
public class WebhookEndpointService {

    static final int MAX_ACTIVE_ENDPOINTS = 5;

    private final MerchantRepository merchants;
    private final WebhookEndpointRepository endpoints;
    private final EventDeliveryRepository deliveries;
    private final SecretBox secrets;
    private final WebhookUrlPolicy urls;
    private final SecureRandom random = new SecureRandom();

    public WebhookEndpointService(MerchantRepository merchants, WebhookEndpointRepository endpoints,
                                  EventDeliveryRepository deliveries, SecretBox secrets, WebhookUrlPolicy urls) {
        this.merchants = merchants;
        this.endpoints = endpoints;
        this.deliveries = deliveries;
        this.secrets = secrets;
        this.urls = urls;
    }

    /** Registers an endpoint. The signing secret is returned here once and never again. */
    @Transactional
    public CreatedEndpoint create(String merchantNumber, UUID customerId, String url) {
        Merchant merchant = owned(merchantNumber, customerId);
        String normalised = urls.requireRegistrable(url);
        if (endpoints.countByMerchantIdAndStatus(merchant.getId(), WebhookEndpoint.ACTIVE) >= MAX_ACTIVE_ENDPOINTS) {
            throw new IllegalStateException("WEBHOOK_ENDPOINT_LIMIT_REACHED");
        }
        byte[] raw = new byte[32];
        random.nextBytes(raw);
        String secret = "whsec_" + Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        String reference = "we_" + UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        WebhookEndpoint endpoint = endpoints.save(new WebhookEndpoint(reference, merchant.getId(), normalised,
                secrets.encrypt(secret), secret.substring(secret.length() - 4)));
        return new CreatedEndpoint(view(endpoint), secret);
    }

    @Transactional(readOnly = true)
    public List<EndpointView> list(String merchantNumber, UUID customerId) {
        Merchant merchant = owned(merchantNumber, customerId);
        return endpoints.findByMerchantIdOrderByCreatedAtDesc(merchant.getId()).stream().map(this::view).toList();
    }

    @Transactional
    public EndpointView disable(String merchantNumber, UUID customerId, String endpointReference) {
        WebhookEndpoint endpoint = ownedEndpoint(merchantNumber, customerId, endpointReference);
        endpoint.disable();
        return view(endpoints.save(endpoint));
    }

    @Transactional(readOnly = true)
    public List<DeliveryView> deliveries(String merchantNumber, UUID customerId, String endpointReference) {
        WebhookEndpoint endpoint = ownedEndpoint(merchantNumber, customerId, endpointReference);
        return deliveries.findByEndpointIdOrderByCreatedAtDesc(endpoint.getId(), PageRequest.of(0, 50)).stream()
                .map(WebhookEndpointService::view).toList();
    }

    @Transactional
    public DeliveryView replay(String merchantNumber, UUID customerId, String endpointReference, UUID deliveryId) {
        WebhookEndpoint endpoint = ownedEndpoint(merchantNumber, customerId, endpointReference);
        if (!WebhookEndpoint.ACTIVE.equals(endpoint.getStatus())) {
            throw new IllegalStateException("WEBHOOK_ENDPOINT_DISABLED");
        }
        EventDelivery delivery = deliveries.findById(deliveryId)
                .filter(d -> d.getEndpointId().equals(endpoint.getId()))
                .orElseThrow(() -> new IllegalArgumentException("WEBHOOK_DELIVERY_NOT_FOUND"));
        delivery.replay(OffsetDateTime.now(ZoneOffset.UTC));
        return view(deliveries.save(delivery));
    }

    private Merchant owned(String merchantNumber, UUID customerId) {
        Merchant merchant = merchants.findByMerchantNumber(merchantNumber)
                .orElseThrow(() -> new IllegalArgumentException("MERCHANT_NOT_FOUND"));
        if (customerId == null || !customerId.equals(merchant.getCustomerId())) {
            // Same response as not found, so merchant numbers cannot be probed.
            throw new IllegalArgumentException("MERCHANT_NOT_FOUND");
        }
        return merchant;
    }

    private WebhookEndpoint ownedEndpoint(String merchantNumber, UUID customerId, String endpointReference) {
        Merchant merchant = owned(merchantNumber, customerId);
        return endpoints.findByEndpointReference(endpointReference)
                .filter(e -> e.getMerchantId().equals(merchant.getId()))
                .orElseThrow(() -> new IllegalArgumentException("WEBHOOK_ENDPOINT_NOT_FOUND"));
    }

    private EndpointView view(WebhookEndpoint e) {
        return new EndpointView(e.getEndpointReference(), e.getUrl(), e.getStatus(), "whsec_…" + e.getSecretHint(),
                e.getCreatedAt());
    }

    private static DeliveryView view(EventDelivery d) {
        return new DeliveryView(d.getId(), d.getEventType(), d.getStatus(), d.getAttempts(), d.getLastResponseCode(),
                d.getLastError(), d.getNextAttemptAt(), d.getCreatedAt(), d.getDeliveredAt());
    }

    public record EndpointView(String endpointReference, String url, String status, String secretHint,
                               OffsetDateTime createdAt) {}

    public record CreatedEndpoint(EndpointView endpoint, String signingSecret) {}

    public record DeliveryView(UUID deliveryId, String eventType, String status, int attempts, Integer lastResponseCode,
                               String lastError, OffsetDateTime nextAttemptAt, OffsetDateTime createdAt,
                               OffsetDateTime deliveredAt) {}
}
