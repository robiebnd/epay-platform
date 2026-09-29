package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.AuditEvent;
import zw.epay.core.domain.OutboxEvent;
import zw.epay.core.repository.AuditEventRepository;
import zw.epay.core.repository.OutboxEventRepository;

import java.util.UUID;

@Service
public class FinancialEventService {
    private final AuditEventRepository audits;
    private final OutboxEventRepository outbox;

    public FinancialEventService(AuditEventRepository audits,OutboxEventRepository outbox){
        this.audits=audits;this.outbox=outbox;
    }

    @Transactional
    public void record(String action,String resourceType,UUID resourceId,UUID actorId,String payload){
        UUID correlationId=UUID.randomUUID();
        audits.save(new AuditEvent("CUSTOMER",actorId,action,resourceType,resourceId,correlationId));
        outbox.save(new OutboxEvent(resourceType,resourceId,action,payload));
    }
}
