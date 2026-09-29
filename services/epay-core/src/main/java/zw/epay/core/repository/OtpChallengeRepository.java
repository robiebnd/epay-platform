package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
import zw.epay.core.domain.OtpChallenge;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge,UUID>{
    Optional<OtpChallenge> findTopByUserIdAndPurposeAndStatusOrderByCreatedAtDesc(UUID userId,String purpose,String status);
}
