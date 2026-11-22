package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.OutboxEvent;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Claims due events for this relay instance. SKIP LOCKED lets several instances relay in
     * parallel without blocking each other or handling the same event twice concurrently.
     */
    @Query(value = """
            select * from epay_audit.outbox_events
            where status = 'PENDING' and (next_attempt_at is null or next_attempt_at <= :now)
            order by created_at
            limit :limit
            for update skip locked
            """, nativeQuery = true)
    List<OutboxEvent> claimDue(@Param("now") OffsetDateTime now, @Param("limit") int limit);

    /** Locks one still-pending event, or returns nothing if another relay holds it or published it. */
    @Query(value = """
            select * from epay_audit.outbox_events
            where id = :id and status = 'PENDING'
            for update skip locked
            """, nativeQuery = true)
    java.util.Optional<OutboxEvent> lockPending(@Param("id") UUID id);

    long countByStatus(String status);
}
