package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.SandboxFunding;

import java.util.Optional;
import java.util.UUID;

public interface SandboxFundingRepository extends JpaRepository<SandboxFunding, UUID> {
    @Query(value = "select pg_advisory_xact_lock(hashtextextended(:lockKey, 0))", nativeQuery = true)
    void lockIdempotencyKey(@Param("lockKey") String lockKey);

    Optional<SandboxFunding> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);
}
