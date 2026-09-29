package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import zw.epay.core.domain.SandboxFunding;

import java.util.Optional;
import java.util.UUID;

public interface SandboxFundingRepository extends JpaRepository<SandboxFunding, UUID> {
    Optional<SandboxFunding> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);
}
