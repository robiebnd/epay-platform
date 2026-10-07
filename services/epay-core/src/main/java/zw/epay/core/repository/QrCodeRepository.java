package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.QrCode;
public interface QrCodeRepository extends JpaRepository<QrCode,UUID>{Optional<QrCode> findByQrReference(String qrReference); List<QrCode> findByMerchantIdAndStatus(UUID merchantId,String status);}