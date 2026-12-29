package com.feedbackbot.dao;

import com.feedbackbot.entity.InviteToken;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface InviteTokenDAO extends JpaRepository<InviteToken, Long> {
    Optional<InviteToken> findByTokenAndIsActiveTrue(String token);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update InviteToken token set token.isActive = false " +
            "where token.isActive = true and token.expiresAt is not null and token.expiresAt <= :now")
    int deactivateExpiredTokens(@Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update InviteToken token " +
            "set token.usedCount = token.usedCount + 1, token.used = true " +
            "where token.id = :id and token.isActive = true " +
            "and (token.expiresAt is null or token.expiresAt > :now)")
    int recordSuccessfulRegistration(@Param("id") Long id, @Param("now") LocalDateTime now);
}
