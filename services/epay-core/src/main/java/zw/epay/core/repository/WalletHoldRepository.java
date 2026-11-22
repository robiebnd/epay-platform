package zw.epay.core.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.WalletHold;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletHoldRepository extends JpaRepository<WalletHold, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from WalletHold h where h.id = :id")
    Optional<WalletHold> findByIdForUpdate(@Param("id") UUID id);

    @Query("select h.id from WalletHold h where h.status = 'ACTIVE' and h.autoExpire = true and h.expiresAt <= :now order by h.expiresAt")
    List<UUID> findExpiredIds(@Param("now") OffsetDateTime now, org.springframework.data.domain.Pageable page);

    @Query("select coalesce(sum(h.amount), 0) from WalletHold h where h.walletId = :walletId and h.status = 'ACTIVE'")
    BigDecimal sumActive(@Param("walletId") UUID walletId);

    List<WalletHold> findByWalletIdAndStatusOrderByCreatedAtDesc(UUID walletId, String status);
}
