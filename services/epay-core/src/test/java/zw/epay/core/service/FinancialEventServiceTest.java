package zw.epay.core.service;

import org.junit.jupiter.api.Test;
import zw.epay.core.domain.AuditEvent;
import zw.epay.core.domain.OutboxEvent;
import zw.epay.core.repository.AuditEventRepository;
import zw.epay.core.repository.OutboxEventRepository;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FinancialEventServiceTest {

    @Test
    void recordCreatesAuditAndOutboxEvent() {
        AuditEventRepository audits = mock(AuditEventRepository.class);
        OutboxEventRepository outbox = mock(OutboxEventRepository.class);
        FinancialEventService service = new FinancialEventService(audits, outbox);

        UUID actor = UUID.randomUUID();
        UUID resource = UUID.randomUUID();

        service.record(
                "WALLET_TRANSFER_COMPLETED",
                "PAYMENT",
                resource,
                actor,
                "{\"amount\":100,\"currency\":\"USD\"}");

        var audit = org.mockito.ArgumentCaptor.forClass(AuditEvent.class);
        var event = org.mockito.ArgumentCaptor.forClass(OutboxEvent.class);

        verify(audits).save(audit.capture());
        verify(outbox).save(event.capture());

        assertEquals(resource, readField(audit.getValue(), "resourceId"));
        assertEquals(actor, readField(audit.getValue(), "actorId"));
        assertEquals(resource, readField(event.getValue(), "aggregateId"));
        assertEquals("WALLET_TRANSFER_COMPLETED", readField(event.getValue(), "eventType"));
        assertEquals("PENDING", readField(event.getValue(), "status"));
    }

    private static Object readField(Object target, String name) {
        try {
            var field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
