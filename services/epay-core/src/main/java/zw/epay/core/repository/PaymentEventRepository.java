package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.PaymentEvent;
public interface PaymentEventRepository extends JpaRepository<PaymentEvent,UUID>{Optional<PaymentEvent> findByEventReference(String ref);List<PaymentEvent> findByCheckoutSessionIdOrderByCreatedAtAsc(UUID checkoutSessionId);}