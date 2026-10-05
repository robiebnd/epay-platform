package zw.epay.core.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import zw.epay.core.domain.Payment;

public interface PaymentRepository extends JpaRepository<Payment,UUID> {
    Optional<Payment> findByPayerIdAndIdempotencyKey(UUID payerId,String idempotencyKey);

    Optional<Payment> findByPaymentNumber(String paymentNumber);

    @Query("""
        select coalesce(sum(p.amount), 0)
        from Payment p
        where p.payerId = :payerId
          and p.status = 'COMPLETED'
          and p.createdAt >= :from
    """)
    BigDecimal sumCompletedAmountSince(@Param("payerId") UUID payerId,@Param("from") OffsetDateTime from);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.paymentNumber = :paymentNumber")
    Optional<Payment> findByPaymentNumberForUpdate(@Param("paymentNumber") String paymentNumber);

    @Query(value = "select pg_advisory_xact_lock(hashtextextended(:lockKey, 0))", nativeQuery = true)
    void lockIdempotencyKey(@Param("lockKey") String lockKey);
}
