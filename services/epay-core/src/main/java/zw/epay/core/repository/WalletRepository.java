package zw.epay.core.repository;
import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param;
import java.util.*; import zw.epay.core.domain.Wallet;
public interface WalletRepository extends JpaRepository<Wallet,UUID>{
 Optional<Wallet> findByOwnerIdAndCurrencyCode(UUID ownerId,String currencyCode);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select w from Wallet w where w.id=:id") Optional<Wallet> findByIdForUpdate(@Param("id") UUID id);
}
