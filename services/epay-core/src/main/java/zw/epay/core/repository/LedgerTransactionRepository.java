package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import zw.epay.core.domain.LedgerTransaction;

import java.util.UUID;

public interface LedgerTransactionRepository extends JpaRepository<LedgerTransaction, UUID> {
}
