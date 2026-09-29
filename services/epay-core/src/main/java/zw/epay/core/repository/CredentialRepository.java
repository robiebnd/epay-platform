package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*; import zw.epay.core.domain.Credential;
public interface CredentialRepository extends JpaRepository<Credential,UUID>{Optional<Credential> findByUserIdAndCredentialType(UUID userId,String credentialType);}
