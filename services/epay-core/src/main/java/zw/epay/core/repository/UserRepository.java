package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*; import zw.epay.core.domain.IdentityUser;
public interface UserRepository extends JpaRepository<IdentityUser,UUID>{Optional<IdentityUser> findByUserNumber(String userNumber);}
