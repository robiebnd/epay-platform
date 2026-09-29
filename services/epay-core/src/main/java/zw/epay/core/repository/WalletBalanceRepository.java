package zw.epay.core.repository;
import org.springframework.data.jpa.repository.*; import java.util.*; import zw.epay.core.domain.WalletBalance;
public interface WalletBalanceRepository extends JpaRepository<WalletBalance,UUID>{}
