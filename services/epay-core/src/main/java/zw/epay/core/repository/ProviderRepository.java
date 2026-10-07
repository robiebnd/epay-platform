package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.Provider;
public interface ProviderRepository extends JpaRepository<Provider,UUID>{Optional<Provider> findByProviderCode(String code);}