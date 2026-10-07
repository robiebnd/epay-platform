package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.PaymentLink;
public interface PaymentLinkRepository extends JpaRepository<PaymentLink,UUID>{Optional<PaymentLink> findByLinkReference(String ref);}