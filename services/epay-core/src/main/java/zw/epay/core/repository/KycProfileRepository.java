package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*; import zw.epay.core.domain.KycProfile;
public interface KycProfileRepository extends JpaRepository<KycProfile,UUID>{List<KycProfile> findBySubjectId(UUID subjectId);}
