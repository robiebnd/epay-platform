package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.SettlementException;
public interface SettlementExceptionRepository extends JpaRepository<SettlementException,UUID>{List<SettlementException> findByBatchId(UUID batchId);}