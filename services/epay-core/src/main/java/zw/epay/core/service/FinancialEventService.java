package zw.epay.core.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.AuditEvent;
import zw.epay.core.domain.Customer;
import zw.epay.core.domain.OutboxEvent;
import zw.epay.core.repository.AuditEventRepository;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.OutboxEventRepository;

import java.util.UUID;

@Service
public class FinancialEventService {
    private final AuditEventRepository audits;
    private final OutboxEventRepository outbox;
    private final CustomerRepository customers;
    private final CustomerNotificationService notifications;

    public FinancialEventService(AuditEventRepository audits, OutboxEventRepository outbox) {
        this(audits, outbox, null, null);
    }

    @Autowired
    public FinancialEventService(AuditEventRepository audits, OutboxEventRepository outbox,
            CustomerRepository customers, CustomerNotificationService notifications) {
        this.audits = audits;
        this.outbox = outbox;
        this.customers = customers;
        this.notifications = notifications;
    }

    @Transactional
    public void record(String action, String resourceType, UUID resourceId, UUID actorId, String payload) {
        UUID correlationId = UUID.randomUUID();
        audits.save(new AuditEvent("CUSTOMER", actorId, action, resourceType, resourceId, correlationId));
        outbox.save(new OutboxEvent(resourceType, resourceId, action, payload));
        if (customers != null && notifications != null && actorId != null) {
            Customer customer = customers.findById(actorId).orElse(null);
            if (customer != null) {
                String title = titleFor(action);
                String message = messageFor(action, payload);
                notifications.createForUser(customer.getUserId(), title, message, categoryFor(action), resourceType, resourceId);
            }
        }
    }

    @Transactional
    public void notifyCustomer(UUID customerId, String title, String message, String category,
            String resourceType, UUID resourceId) {
        if (customers == null || notifications == null || customerId == null) return;
        customers.findById(customerId).ifPresent(c ->
                notifications.createForUser(c.getUserId(), title, message, category, resourceType, resourceId));
    }

    private String titleFor(String action) {
        if (action == null) return "Account update";
        if (action.contains("TRANSFER") && action.contains("COMPLETED")) return "Transfer sent";
        if (action.contains("FUND")) return "Wallet funding update";
        if (action.contains("WITHDRAW")) return "Withdrawal update";
        return "Account activity";
    }

    private String messageFor(String action, String payload) {
        if (action != null && action.contains("WALLET_TRANSFER_COMPLETED")) return "Your wallet transfer was completed successfully.";
        if (action != null && action.contains("FUND")) return "Your wallet funding activity has been recorded.";
        if (action != null && action.contains("WITHDRAW")) return "Your withdrawal status has changed.";
        return "There is a new update on your e-Pay account.";
    }

    private String categoryFor(String action) {
        if (action != null && action.contains("TRANSFER")) return "TRANSACTION";
        if (action != null && action.contains("WITHDRAW")) return "WITHDRAWAL";
        if (action != null && action.contains("SECURITY")) return "SECURITY";
        return "ACCOUNT";
    }
}
