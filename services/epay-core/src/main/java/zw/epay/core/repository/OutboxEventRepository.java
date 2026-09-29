package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import zw.epay.core.domain.OutboxEvent;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent,UUID> {}
