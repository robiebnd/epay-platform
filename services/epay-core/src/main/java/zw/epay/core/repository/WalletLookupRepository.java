package zw.epay.core.repository;
import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import zw.epay.core.domain.Wallet; import java.util.*;
public interface WalletLookupRepository extends JpaRepository<Wallet,UUID>{@Query("select w from Wallet w where w.walletNumber=:n") Optional<Wallet> findByWalletNumber(@Param("n") String n);}
