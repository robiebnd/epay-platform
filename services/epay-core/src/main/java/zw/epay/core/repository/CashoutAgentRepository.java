package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import zw.epay.core.domain.CashoutAgent;
import java.util.Optional;
import java.util.UUID;

public interface CashoutAgentRepository extends JpaRepository<CashoutAgent, UUID> {
    Optional<CashoutAgent> findByUserIdAndStatus(UUID userId, String status);
    Optional<CashoutAgent> findByAgentNumberAndStatus(String agentNumber, String status);
}
