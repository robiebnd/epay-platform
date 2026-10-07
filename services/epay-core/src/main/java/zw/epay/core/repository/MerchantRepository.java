package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.Merchant;
public interface MerchantRepository extends JpaRepository<Merchant,UUID>{Optional<Merchant> findByMerchantNumber(String merchantNumber);}