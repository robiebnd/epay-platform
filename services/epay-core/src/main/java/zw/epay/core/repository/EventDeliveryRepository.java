package zw.epay.core.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.EventDelivery;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface EventDeliveryRepository extends JpaRepository<EventDelivery, UUID> {

    boolean existsByEndpointIdAndEventId(UUID endpointId, UUID eventId);

    @Query(value = """
            select * from epay_gateway.event_deliveries
            where status = 'PENDING' and next_attempt_at <= :now
            order by next_attempt_at
            limit :limit
            for update skip locked
            """, nativeQuery = true)
    List<EventDelivery> claimDue(@Param("now") OffsetDateTime now, @Param("limit") int limit);

    @Query(value = """
            select * from epay_gateway.event_deliveries
            where id = :id and status = 'PENDING' and next_attempt_at <= :now
            for update skip locked
            """, nativeQuery = true)
    java.util.Optional<EventDelivery> lockDue(@Param("id") UUID id, @Param("now") OffsetDateTime now);

    List<EventDelivery> findByEndpointIdOrderByCreatedAtDesc(UUID endpointId, Pageable page);
}
