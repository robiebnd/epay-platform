package zw.epay.core.transfer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OutboundTransferEventRepository extends JpaRepository<OutboundTransferEvent, UUID> {
    List<OutboundTransferEvent> findByTransferIdOrderByCreatedAtAsc(UUID transferId);
}
