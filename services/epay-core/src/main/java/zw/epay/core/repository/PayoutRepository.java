package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.Payout;
public interface PayoutRepository extends JpaRepository<Payout,UUID>{Optional<Payout> findByMerchantIdAndIdempotencyKey(UUID merchantId,String key);}