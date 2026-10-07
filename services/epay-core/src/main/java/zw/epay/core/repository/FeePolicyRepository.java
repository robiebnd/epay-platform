package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.FeePolicy;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface FeePolicyRepository extends JpaRepository<FeePolicy, UUID> {
    @Query("""
        select f from FeePolicy f
        where f.channel = :channel
          and f.paymentMethod = :paymentMethod
          and f.currencyCode = :currencyCode
          and f.active = true
          and f.effectiveFrom <= :at
          and (f.effectiveTo is null or f.effectiveTo > :at)
        order by f.effectiveFrom desc
    """)
    Optional<FeePolicy> findActive(
            @Param("channel") String channel,
            @Param("paymentMethod") String paymentMethod,
            @Param("currencyCode") String currencyCode,
            @Param("at") OffsetDateTime at);
}
