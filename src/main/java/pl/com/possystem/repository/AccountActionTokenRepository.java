package pl.com.possystem.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.com.possystem.domain.AccountTokenType;
import pl.com.possystem.entity.AccountActionToken;

import java.util.Optional;

public interface AccountActionTokenRepository extends JpaRepository<AccountActionToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT token FROM AccountActionToken token
            WHERE token.tokenHash = :tokenHash
              AND token.tokenType = :tokenType
              AND token.consumedAt IS NULL
            """)
    Optional<AccountActionToken> findUsableTokenForUpdate(
            @Param("tokenHash") String tokenHash,
            @Param("tokenType") AccountTokenType tokenType);

    void deleteByUserIdAndTokenTypeAndConsumedAtIsNull(Long userId, AccountTokenType tokenType);
}
