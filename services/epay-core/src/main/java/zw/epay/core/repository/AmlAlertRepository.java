package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.AmlAlert;
public interface AmlAlertRepository extends JpaRepository<AmlAlert,UUID>{List<AmlAlert> findBySubjectIdOrderByCreatedAtDesc(UUID subjectId);}