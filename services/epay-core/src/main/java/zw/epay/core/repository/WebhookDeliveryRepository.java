package zw.epay.core.repository;
import org.springframework.data.jpa.repository.*; import java.time.OffsetDateTime; import java.util.*; import zw.epay.core.domain.WebhookDelivery;
public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery,UUID>{List<WebhookDelivery> findByStatusAndNextAttemptAtLessThanEqual(String status,OffsetDateTime now);}