package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*; import zw.epay.core.domain.Customer;
public interface CustomerRepository extends JpaRepository<Customer,UUID>{Optional<Customer> findByUserId(UUID userId);}
