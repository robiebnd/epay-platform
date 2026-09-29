package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.LedgerAccount;
public interface LedgerAccountRepository extends JpaRepository<LedgerAccount,UUID>{Optional<LedgerAccount> findByOwnerIdAndCurrencyCode(UUID ownerId,String currencyCode);}
