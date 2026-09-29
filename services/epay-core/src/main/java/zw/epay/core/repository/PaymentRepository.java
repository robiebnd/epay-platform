package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.Payment;
public interface PaymentRepository extends JpaRepository<Payment,UUID>{Optional<Payment> findByPayerIdAndIdempotencyKey(UUID payerId,String idempotencyKey);}
