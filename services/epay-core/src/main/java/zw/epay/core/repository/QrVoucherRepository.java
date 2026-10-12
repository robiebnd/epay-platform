package zw.epay.core.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.QrVoucher;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface QrVoucherRepository extends JpaRepository<QrVoucher, UUID> {
    @Query(value = "select pg_advisory_xact_lock(hashtextextended(:lockKey, 0))", nativeQuery = true)
    void lockIdempotencyKey(@Param("lockKey") String lockKey);
    Optional<QrVoucher> findByVoucherReference(String voucherReference);
    List<QrVoucher> findByCreatorCustomerIdOrderByCreatedAtDesc(UUID creatorCustomerId);
    Optional<QrVoucher> findByCreatorCustomerIdAndIdempotencyKey(UUID creatorCustomerId, String idempotencyKey);
    List<QrVoucher> findTop100ByStatusInAndExpiresAtBeforeOrderByExpiresAtAsc(List<String> statuses, java.time.OffsetDateTime now);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from QrVoucher v where v.voucherReference = :reference")
    Optional<QrVoucher> findByVoucherReferenceForUpdate(@Param("reference") String reference);
}