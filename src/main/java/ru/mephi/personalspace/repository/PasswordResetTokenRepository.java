package ru.mephi.personalspace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mephi.personalspace.domain.PasswordResetToken;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    Optional<PasswordResetToken> findByTokenHash(String tokenHash);
    @Query("select t.user.id from PasswordResetToken t where t.tokenHash = :hash")
    Optional<Long> findUserIdByHash(@Param("hash") String hash);
    boolean existsByUser_IdAndExpiresAtAfter(Long userId, Instant threshold);
    List<PasswordResetToken> findByUser_IdAndUsedAtIsNull(Long userId);
}
