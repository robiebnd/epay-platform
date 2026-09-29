package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
import zw.epay.core.domain.Beneficiary;
public interface BeneficiaryRepository extends JpaRepository<Beneficiary,UUID>{
 List<Beneficiary> findByCustomerIdAndStatusOrderByNicknameAsc(UUID customerId,String status);
 Optional<Beneficiary> findByIdAndCustomerId(UUID id,UUID customerId);
 boolean existsByCustomerIdAndWalletNumber(UUID customerId,String walletNumber);
}