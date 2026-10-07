package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.LedgerTransaction;
public interface LedgerTransactionRepository extends JpaRepository<LedgerTransaction,UUID>{Optional<LedgerTransaction> findByTransactionNumber(String transactionNumber);}