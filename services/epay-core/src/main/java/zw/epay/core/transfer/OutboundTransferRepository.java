package zw.epay.core.transfer;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OutboundTransferRepository extends JpaRepository<OutboundTransfer, UUID> {

    Optional<OutboundTransfer> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);

    Optional<OutboundTransfer> findByTransferReference(String transferReference);

    List<OutboundTransfer> findByCustomerIdOrderByCreatedAtDesc(UUID customerId, Pageable page);

    /** Locks one transfer, skipping it if another worker holds it. */
    @Query(value = "select * from epay_payment.outbound_transfers where id = :id for update skip locked", nativeQuery = true)
    Optional<OutboundTransfer> lockSkip(@Param("id") UUID id);

    /** Locks one transfer, waiting for any other holder. */
    @Query(value = "select * from epay_payment.outbound_transfers where id = :id for update", nativeQuery = true)
    Optional<OutboundTransfer> lock(@Param("id") UUID id);

    @Query(value = """
            select id from epay_payment.outbound_transfers
            where status in ('PROCESSING', 'UNKNOWN') and next_check_at <= :now
            order by next_check_at limit :limit
            """, nativeQuery = true)
    List<UUID> findDueForCheck(@Param("now") OffsetDateTime now, @Param("limit") int limit);

    @Query(value = """
            select id from epay_payment.outbound_transfers
            where status = 'REQUIRES_ACTION' and expires_at <= :now
            order by expires_at limit :limit
            """, nativeQuery = true)
    List<UUID> findExpiredAwaitingAction(@Param("now") OffsetDateTime now, @Param("limit") int limit);
}
