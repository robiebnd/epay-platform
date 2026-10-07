package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.RiskCase;
public interface RiskCaseRepository extends JpaRepository<RiskCase,UUID>{List<RiskCase> findBySubjectIdOrderByCreatedAtDesc(UUID subjectId);}