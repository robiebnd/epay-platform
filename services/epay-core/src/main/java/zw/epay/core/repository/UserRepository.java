package zw.epay.core.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import zw.epay.core.domain.IdentityUser;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<IdentityUser, UUID> {
    Optional<IdentityUser> findByUserNumber(String userNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from IdentityUser u where u.id = :id")
    Optional<IdentityUser> findByIdForUpdate(@Param("id") UUID id);
}
