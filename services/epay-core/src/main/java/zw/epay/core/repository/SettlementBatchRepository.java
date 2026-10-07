package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.SettlementBatch;
public interface SettlementBatchRepository extends JpaRepository<SettlementBatch,UUID>{Optional<SettlementBatch> findByBatchReference(String ref);}