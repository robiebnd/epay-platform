package zw.epay.core.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.WithdrawalRequest;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WithdrawalRequestRepository extends JpaRepository<WithdrawalRequest, UUID> {
    @Query(value = "select pg_advisory_xact_lock(hashtextextended(:lockKey, 0))", nativeQuery = true)
    void lockIdempotencyKey(@Param("lockKey") String lockKey);
    Optional<WithdrawalRequest> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);
    List<WithdrawalRequest> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);
    Optional<WithdrawalRequest> findByWithdrawalReferenceAndCustomerId(String reference, UUID customerId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WithdrawalRequest w where w.withdrawalReference = :reference and w.customerId = :customerId")
    Optional<WithdrawalRequest> findByReferenceAndCustomerForUpdate(@Param("reference") String reference, @Param("customerId") UUID customerId);
    List<WithdrawalRequest> findTop100ByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(String status, java.time.OffsetDateTime now);
    List<WithdrawalRequest> findTop100ByAssignedAgentIdAndStatusAndExpiresAtAfterOrderByCreatedAtAsc(UUID agentId, String status, java.time.OffsetDateTime now);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WithdrawalRequest w where w.withdrawalReference = :reference")
    Optional<WithdrawalRequest> findByReferenceForUpdate(@Param("reference") String reference);
}
