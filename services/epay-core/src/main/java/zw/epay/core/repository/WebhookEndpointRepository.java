package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import zw.epay.core.domain.WebhookEndpoint;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint, UUID> {
    List<WebhookEndpoint> findByMerchantIdAndStatus(UUID merchantId, String status);
    List<WebhookEndpoint> findByMerchantIdOrderByCreatedAtDesc(UUID merchantId);
    Optional<WebhookEndpoint> findByEndpointReference(String endpointReference);
    long countByMerchantIdAndStatus(UUID merchantId, String status);
}
