package zw.epay.core.webhook;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import zw.epay.core.domain.EventDelivery;
import zw.epay.core.domain.OutboxEvent;
import zw.epay.core.domain.Payment;
import zw.epay.core.domain.WebhookEndpoint;
import zw.epay.core.repository.EventDeliveryRepository;
import zw.epay.core.repository.PaymentRepository;
import zw.epay.core.repository.RefundRepository;
import zw.epay.core.repository.WebhookEndpointRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MerchantEventFanoutTest {

    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final RefundRepository refunds = mock(RefundRepository.class);
    private final WebhookEndpointRepository endpoints = mock(WebhookEndpointRepository.class);
    private final EventDeliveryRepository deliveries = mock(EventDeliveryRepository.class);
    private final MerchantEventFanout fanout = new MerchantEventFanout(payments, refunds, endpoints, deliveries,
            new ObjectMapper());

    @Test
    void merchantPaymentCreatesOneSignedEventPerActiveEndpoint() throws Exception {
        UUID merchantId = UUID.randomUUID();
        Payment payment = new Payment("PAY-1", UUID.randomUUID(), "CUSTOMER", UUID.randomUUID(), "MERCHANT",
                merchantId, new BigDecimal("100.000000"), new BigDecimal("2.000000"), BigDecimal.ZERO,
                new BigDecimal("102.000000"), "USD", "checkout:CHK-1", "CHK-1");
        OutboxEvent event = event("PAYMENT_CAPTURED");
        when(payments.findById(event.getAggregateId())).thenReturn(Optional.of(payment));
        WebhookEndpoint a = endpoint(merchantId);
        WebhookEndpoint b = endpoint(merchantId);
        when(endpoints.findByMerchantIdAndStatus(merchantId, WebhookEndpoint.ACTIVE)).thenReturn(List.of(a, b));

        fanout.handle(event);

        ArgumentCaptor<EventDelivery> saved = ArgumentCaptor.forClass(EventDelivery.class);
        verify(deliveries, times(2)).save(saved.capture());
        JsonNode body = new ObjectMapper().readTree(saved.getValue().getPayload());
        assertEquals("payment.succeeded", body.get("type").asText());
        assertEquals("100.00", body.at("/data/object/amount").asText());
        assertTrue(body.at("/data/object/amount").isTextual(), "amounts must be strings");
        assertEquals(MerchantEventFanout.eventId(event.getId()), body.get("id").asText());
    }

    @Test
    void customerToCustomerTransferIsNotSentToMerchants() {
        Payment payment = new Payment("PAY-2", UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("5.00"), "USD", "idem", "ref");
        OutboxEvent event = event("PAYMENT_CAPTURED");
        when(payments.findById(event.getAggregateId())).thenReturn(Optional.of(payment));

        fanout.handle(event);

        verifyNoInteractions(endpoints, deliveries);
    }

    @Test
    void alreadyEnqueuedDeliveryIsNotDuplicated() {
        UUID merchantId = UUID.randomUUID();
        Payment payment = new Payment("PAY-3", UUID.randomUUID(), "CUSTOMER", UUID.randomUUID(), "MERCHANT",
                merchantId, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.TEN, "USD", "k", "r");
        OutboxEvent event = event("PAYMENT_CAPTURED");
        when(payments.findById(event.getAggregateId())).thenReturn(Optional.of(payment));
        WebhookEndpoint a = endpoint(merchantId);
        when(endpoints.findByMerchantIdAndStatus(merchantId, WebhookEndpoint.ACTIVE)).thenReturn(List.of(a));
        when(deliveries.existsByEndpointIdAndEventId(a.getId(), event.getId())).thenReturn(true);

        fanout.handle(event);

        verify(deliveries, never()).save(any());
    }

    @Test
    void onlyMerchantEventsAreSupported() {
        assertTrue(fanout.supports(event("PAYMENT_CAPTURED")));
        assertTrue(fanout.supports(event("PAYMENT_REFUNDED")));
        assertFalse(fanout.supports(event("SANDBOX_FUNDING_COMPLETED")));
    }

    private static OutboxEvent event(String type) {
        OutboxEvent event = new OutboxEvent("PAYMENT", UUID.randomUUID(), type, "{}");
        set(OutboxEvent.class, event, "id", UUID.randomUUID());
        return event;
    }

    private static WebhookEndpoint endpoint(UUID merchantId) {
        WebhookEndpoint e = new WebhookEndpoint("we_" + UUID.randomUUID(), merchantId, "https://shop.example.com/h",
                "v1:x", "abcd");
        set(WebhookEndpoint.class, e, "id", UUID.randomUUID());
        return e;
    }

    private static <T> void set(Class<T> type, T target, String field, Object value) {
        try {
            var f = type.getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
