package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import zw.epay.core.domain.AuditEvent;
import java.util.UUID;

public interface AuditEventRepository extends JpaRepository<AuditEvent,UUID> {}
