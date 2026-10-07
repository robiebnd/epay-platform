package zw.epay.core.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
import zw.epay.core.domain.SettlementBatch;

public interface SettlementBatchRepository extends JpaRepository<SettlementBatch, UUID> {
    Optional<SettlementBatch> findByBatchReference(String ref);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from SettlementBatch b where b.batchReference=:ref")
    Optional<SettlementBatch> findByBatchReferenceForUpdate(@Param("ref") String ref);
}
