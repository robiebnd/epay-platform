package zw.epay.core.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.WalletBalance;

import java.util.*;

public interface WalletBalanceRepository extends JpaRepository<WalletBalance, UUID> {
    @Query("select b from WalletBalance b where b.walletId=:walletId")
    Optional<WalletBalance> findByWalletId(@Param("walletId") UUID walletId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from WalletBalance b where b.walletId=:walletId")
    Optional<WalletBalance> findByWalletIdForUpdate(@Param("walletId") UUID walletId);
}
