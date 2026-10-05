package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.*;
import zw.epay.core.domain.JournalLine;

public interface JournalLineRepository extends JpaRepository<JournalLine,UUID>{
    List<JournalLine> findByJournalEntryId(UUID journalEntryId);

    @Query("""
        select coalesce(sum(l.amount), 0)
        from JournalLine l
        where l.journalEntryId = :journalEntryId
          and l.direction = :direction
    """)
    BigDecimal sumAmountByJournalEntryAndDirection(
            @Param("journalEntryId") UUID journalEntryId,
            @Param("direction") String direction);

    @Query("""
        select coalesce(sum(case when l.direction = 'CREDIT' then l.amount else -l.amount end), 0)
        from JournalLine l
        where l.ledgerAccountId = :accountId
          and l.currencyCode = :currencyCode
    """)
    BigDecimal calculateNetBalance(@Param("accountId") UUID accountId,
                                   @Param("currencyCode") String currencyCode);
}
