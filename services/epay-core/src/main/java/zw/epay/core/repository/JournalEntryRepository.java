package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.JournalEntry;
public interface JournalEntryRepository extends JpaRepository<JournalEntry,UUID>{}
