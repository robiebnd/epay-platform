package zw.epay.core.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PaymentStateMachineTest {

    private static Payment payment() {
        return new Payment("PAY-1", UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                BigDecimal.TEN, "USD", "k", "r");
    }

    @Test
    void unknownResolvesOnlyToCompletedOrFailed() {
        Payment p = payment();
        p.transitionTo(Payment.PROCESSING);
        p.transitionTo(Payment.UNKNOWN);
        assertThrows(IllegalStateException.class, () -> p.transitionTo(Payment.CANCELLED));
        p.transitionTo(Payment.COMPLETED);
        assertNotNull(p.getCompletedAt());
    }

    @Test
    void completedCannotReturnToProcessing() {
        Payment p = payment();
        p.transitionTo(Payment.PROCESSING);
        p.transitionTo(Payment.COMPLETED);
        assertThrows(IllegalStateException.class, () -> p.transitionTo(Payment.PROCESSING));
        assertThrows(IllegalStateException.class, () -> p.transitionTo(Payment.PENDING));
    }

    @Test
    void disputeLifecycle() {
        Payment p = payment();
        p.transitionTo(Payment.PROCESSING);
        p.transitionTo(Payment.COMPLETED);
        p.transitionTo(Payment.DISPUTED);
        p.transitionTo(Payment.REFUNDED);
        assertThrows(IllegalStateException.class, () -> p.transitionTo(Payment.COMPLETED));
    }

    @Test
    void authorizedThenCaptured() {
        Payment p = payment();
        p.transitionTo(Payment.PROCESSING);
        p.transitionTo(Payment.AUTHORIZED);
        p.transitionTo(Payment.COMPLETED);
        assertEquals(Payment.COMPLETED, p.getStatus());
    }

    @Test
    void expiredIsTerminal() {
        Payment p = payment();
        p.transitionTo(Payment.EXPIRED);
        assertThrows(IllegalStateException.class, () -> p.transitionTo(Payment.PROCESSING));
    }
}
