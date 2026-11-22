package zw.epay.core.domain;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/** A merchant's registered HTTPS endpoint for signed event notifications. */
@Entity
@Table(name = "webhook_endpoints", schema = "epay_gateway")
public class WebhookEndpoint {
    public static final String ACTIVE = "ACTIVE", DISABLED = "DISABLED";

    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(name = "endpoint_reference", nullable = false, unique = true) private String endpointReference;
    @Column(name = "merchant_id", nullable = false) private UUID merchantId;
    @Column(nullable = false) private String url;
    @Column(name = "secret_ciphertext", nullable = false) private String secretCiphertext;
    @Column(name = "secret_hint", nullable = false) private String secretHint;
    @Column(nullable = false) private String status;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;
    @Column(name = "disabled_at") private OffsetDateTime disabledAt;

    protected WebhookEndpoint() {}

    public WebhookEndpoint(String endpointReference, UUID merchantId, String url, String secretCiphertext, String secretHint) {
        this.endpointReference = endpointReference;
        this.merchantId = merchantId;
        this.url = url;
        this.secretCiphertext = secretCiphertext;
        this.secretHint = secretHint;
        this.status = ACTIVE;
    }

    @PrePersist void prePersist() { createdAt = OffsetDateTime.now(ZoneOffset.UTC); }

    public void disable() {
        status = DISABLED;
        disabledAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public UUID getId() { return id; }
    public String getEndpointReference() { return endpointReference; }
    public UUID getMerchantId() { return merchantId; }
    public String getUrl() { return url; }
    public String getSecretCiphertext() { return secretCiphertext; }
    public String getSecretHint() { return secretHint; }
    public String getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
