package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.Invoice;
public interface InvoiceRepository extends JpaRepository<Invoice,UUID>{List<Invoice> findByMerchantIdOrderByCreatedAtDesc(UUID merchantId); Optional<Invoice> findByInvoiceNumber(String number);}