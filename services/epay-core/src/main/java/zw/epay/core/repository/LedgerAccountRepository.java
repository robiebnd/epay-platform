package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import zw.epay.core.domain.LedgerAccount;

import java.util.Optional;
import java.util.UUID;

public interface LedgerAccountRepository extends JpaRepository<LedgerAccount, UUID> {
    Optional<LedgerAccount> findByOwnerIdAndCurrencyCode(UUID ownerId, String currencyCode);
    Optional<LedgerAccount> findByAccountNumber(String accountNumber);
}
