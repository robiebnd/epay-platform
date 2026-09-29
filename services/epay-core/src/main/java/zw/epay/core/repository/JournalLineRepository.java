package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.JournalLine;
public interface JournalLineRepository extends JpaRepository<JournalLine,UUID>{List<JournalLine> findByJournalEntryId(UUID journalEntryId);}
