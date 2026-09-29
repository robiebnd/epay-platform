package zw.epay.core.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.JournalLine;

import java.util.UUID;

public interface StatementRepository extends JpaRepository<JournalLine, UUID> {

    interface StatementRow {
        String getTransactionNumber();
        String getTransactionType();
        String getStatus();
        String getDirection();
        java.math.BigDecimal getAmount();
        String getCurrencyCode();
        String getReference();
        String getDescription();
        java.time.OffsetDateTime getCreatedAt();
    }

    @Query(value = """
        SELECT
            t.transaction_number AS transactionNumber,
            t.transaction_type AS transactionType,
            t.status AS status,
            jl.direction AS direction,
            jl.amount AS amount,
            jl.currency_code AS currencyCode,
            je.reference AS reference,
            je.description AS description,
            t.created_at AS createdAt
        FROM epay_ledger.journal_lines jl
        JOIN epay_ledger.journal_entries je
          ON je.id = jl.journal_entry_id
        JOIN epay_ledger.transactions t
          ON t.id = je.transaction_id
        WHERE jl.ledger_account_id = :ledgerAccountId
        ORDER BY t.created_at DESC, jl.id DESC
        """,
        countQuery = """
        SELECT COUNT(*)
        FROM epay_ledger.journal_lines jl
        WHERE jl.ledger_account_id = :ledgerAccountId
        """,
        nativeQuery = true)
    Page<StatementRow> findStatement(
        @Param("ledgerAccountId") UUID ledgerAccountId,
        Pageable pageable
    );
}
