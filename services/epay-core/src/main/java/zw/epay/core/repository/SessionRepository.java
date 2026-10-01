package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
import zw.epay.core.domain.Session;

public interface SessionRepository extends JpaRepository<Session, UUID> {
    Optional<Session> findBySessionReference(String sessionReference);
    List<Session> findByUserIdAndStatus(UUID userId, String status);
    Optional<Session> findByRefreshTokenHashAndStatus(String refreshTokenHash, String status);
}
