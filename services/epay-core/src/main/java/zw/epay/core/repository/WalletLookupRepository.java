package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.Wallet;

import java.util.Optional;
import java.util.UUID;

public interface WalletLookupRepository extends JpaRepository<Wallet, UUID> {
    @Query("select w from Wallet w where w.walletNumber = :n")
    Optional<Wallet> findByWalletNumber(@Param("n") String n);

    Optional<Wallet> findByOwnerIdAndCurrencyCode(UUID ownerId, String currencyCode);
}
