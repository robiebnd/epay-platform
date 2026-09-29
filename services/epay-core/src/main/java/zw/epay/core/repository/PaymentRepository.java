package zw.epay.core.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.*;
import zw.epay.core.domain.Payment;

public interface PaymentRepository extends JpaRepository<Payment,UUID> {
    Optional<Payment> findByPayerIdAndIdempotencyKey(UUID payerId,String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.paymentNumber = :paymentNumber")
    Optional<Payment> findByPaymentNumberForUpdate(@Param("paymentNumber") String paymentNumber);
}
