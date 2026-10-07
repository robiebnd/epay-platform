package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import org.springframework.data.jpa.repository.Query; import java.time.OffsetDateTime; import java.util.*; import zw.epay.core.domain.SettlementItem;
public interface SettlementItemRepository extends JpaRepository<SettlementItem,UUID>{
 boolean existsByBatchIdAndPaymentId(UUID batchId,UUID paymentId);
 List<SettlementItem> findByBatchId(UUID batchId);
 @Query("select coalesce(sum(i.amount),0),coalesce(sum(i.feeAmount),0),coalesce(sum(i.netAmount),0),count(i) from SettlementItem i where i.batchId=:batchId")
 Object[] totals(UUID batchId);
}