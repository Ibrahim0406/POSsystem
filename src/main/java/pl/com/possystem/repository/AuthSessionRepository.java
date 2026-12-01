package pl.com.possystem.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.com.possystem.entity.AuthSession;

import java.util.Optional;

public interface AuthSessionRepository extends JpaRepository<AuthSession, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT authSession FROM AuthSession authSession WHERE authSession.refreshTokenHash = :tokenHash")
    Optional<AuthSession> findByRefreshTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @EntityGraph(attributePaths = "user")
    Optional<AuthSession> findBySessionIdAndRevokedAtIsNull(String sessionId);
}
