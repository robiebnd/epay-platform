package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import zw.epay.core.domain.ExpoPushToken;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpoPushTokenRepository extends JpaRepository<ExpoPushToken, UUID> {
    Optional<ExpoPushToken> findByExpoPushToken(String token);
    List<ExpoPushToken> findByUserId(UUID userId);
}
