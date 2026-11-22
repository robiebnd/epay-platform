package zw.epay.core.webhook;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import zw.epay.core.config.ApiVersion;
import zw.epay.core.domain.EventDelivery;
import zw.epay.core.domain.OutboxEvent;
import zw.epay.core.domain.Payment;
import zw.epay.core.domain.Refund;
import zw.epay.core.domain.WebhookEndpoint;
import zw.epay.core.repository.EventDeliveryRepository;
import zw.epay.core.repository.PaymentRepository;
import zw.epay.core.repository.RefundRepository;
import zw.epay.core.repository.WebhookEndpointRepository;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Turns merchant-relevant outbox events into one webhook delivery per active endpoint.
 *
 * <p>The webhook payload is built from the current database records (not the internal event
 * payload) so its schema is stable and versioned. Amounts are decimal strings. Idempotent: an
 * (endpoint, event) pair is enqueued at most once.
 */
@Component
public class MerchantEventFanout implements OutboxEventHandler {

    static final Set<String> SUPPORTED = Set.of("PAYMENT_CAPTURED", "PAYMENT_REFUNDED");
    static final int MAX_DELIVERY_ATTEMPTS = 12;

    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final WebhookEndpointRepository endpoints;
    private final EventDeliveryRepository deliveries;
    private final ObjectMapper json;

    public MerchantEventFanout(PaymentRepository payments, RefundRepository refunds,
                               WebhookEndpointRepository endpoints, EventDeliveryRepository deliveries,
                               ObjectMapper json) {
        this.payments = payments;
        this.refunds = refunds;
        this.endpoints = endpoints;
        this.deliveries = deliveries;
        this.json = json.copy();
    }

    @Override
    public boolean supports(OutboxEvent event) {
        return SUPPORTED.contains(event.getEventType());
    }

    @Override
    public void handle(OutboxEvent event) {
        Optional<Webhook> webhook = switch (event.getEventType()) {
            case "PAYMENT_CAPTURED" -> payments.findById(event.getAggregateId())
                    .filter(p -> "MERCHANT".equals(p.getPayeeType()))
                    .map(p -> new Webhook(p.getPayeeId(), "payment.succeeded", paymentObject(p)));
            case "PAYMENT_REFUNDED" -> refunds.findById(event.getAggregateId())
                    .flatMap(r -> payments.findById(r.getPaymentId())
                            .filter(p -> "MERCHANT".equals(p.getPayeeType()))
                            .map(p -> new Webhook(p.getPayeeId(), "refund.succeeded", refundObject(r, p))));
            default -> Optional.empty();
        };
        webhook.ifPresent(w -> enqueue(event, w));
    }

    private void enqueue(OutboxEvent event, Webhook webhook) {
        var targets = endpoints.findByMerchantIdAndStatus(webhook.merchantId(), WebhookEndpoint.ACTIVE);
        if (targets.isEmpty()) {
            return;
        }
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("id", eventId(event.getId()));
        envelope.put("object", "event");
        envelope.put("type", webhook.type());
        envelope.put("api_version", ApiVersion.LATEST.toString());
        envelope.put("created", event.getCreatedAt() == null ? null : event.getCreatedAt().toString());
        envelope.put("data", Map.of("object", webhook.object()));
        String payload = write(envelope);
        for (WebhookEndpoint endpoint : targets) {
            if (!deliveries.existsByEndpointIdAndEventId(endpoint.getId(), event.getId())) {
                deliveries.save(new EventDelivery(endpoint.getId(), event.getId(), webhook.type(), payload,
                        MAX_DELIVERY_ATTEMPTS));
            }
        }
    }

    static String eventId(UUID outboxId) {
        return "evt_" + outboxId.toString().replace("-", "");
    }

    private static Map<String, Object> paymentObject(Payment p) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("object", "payment");
        o.put("payment_number", p.getPaymentNumber());
        o.put("status", p.getStatus());
        o.put("amount", amount(p.getAmount()));
        o.put("fee", amount(p.getFeeAmount()));
        o.put("tax", amount(p.getTaxAmount()));
        o.put("total", amount(p.getTotalAmount()));
        o.put("currency", p.getCurrencyCode());
        o.put("reference", p.getReference());
        o.put("created_at", p.getCreatedAt() == null ? null : p.getCreatedAt().toString());
        o.put("completed_at", p.getCompletedAt() == null ? null : p.getCompletedAt().toString());
        return o;
    }

    private static Map<String, Object> refundObject(Refund r, Payment p) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("object", "refund");
        o.put("refund_number", r.getRefundNumber());
        o.put("payment_number", p.getPaymentNumber());
        o.put("status", r.getStatus());
        o.put("amount", amount(r.getAmount()));
        o.put("currency", r.getCurrencyCode());
        o.put("payment_reference", p.getReference());
        return o;
    }

    private static String amount(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().scale() < 2
                ? value.setScale(2).toPlainString() : value.stripTrailingZeros().toPlainString();
    }

    private String write(Map<String, Object> envelope) {
        try {
            return json.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("WEBHOOK_SERIALIZATION_FAILED", e);
        }
    }

    private record Webhook(UUID merchantId, String type, Map<String, Object> object) {}
}
