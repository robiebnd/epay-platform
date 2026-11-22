package zw.epay.core.transfer;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "outbound_transfer_events", schema = "epay_payment")
public class OutboundTransferEvent {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(name = "transfer_id", nullable = false) private UUID transferId;
    @Column(name = "from_status") private String fromStatus;
    @Column(name = "to_status", nullable = false) private String toStatus;
    @Column private String detail;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;

    protected OutboundTransferEvent() {}

    public OutboundTransferEvent(UUID transferId, TransferStatus from, TransferStatus to, String detail) {
        this.transferId = transferId;
        this.fromStatus = from == null ? null : from.name();
        this.toStatus = to.name();
        this.detail = detail == null ? null : detail.substring(0, Math.min(200, detail.length()));
    }

    @PrePersist void prePersist() { createdAt = OffsetDateTime.now(ZoneOffset.UTC); }

    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public String getDetail() { return detail; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
