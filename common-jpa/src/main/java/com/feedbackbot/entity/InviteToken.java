package com.feedbackbot.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "invite_token")
@Getter @Setter @Builder
@NoArgsConstructor @AllArgsConstructor
public class InviteToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String token;

    @Column(nullable = false)
    private String branch;

    @Column(nullable = false)
    @Builder.Default
    private boolean isActive = true;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(nullable = false)
    @Builder.Default
    private Boolean used = false;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "used_count", nullable = false)
    @Builder.Default
    private Long usedCount = 0L;

    /**
     * Effective availability shared by invite validation and API responses.
     * A null expiry is treated as no expiry; otherwise the token expires at
     * the exact expiresAt instant.
     */
    public boolean isAvailableAt(LocalDateTime now) {
        return isActive && (expiresAt == null || expiresAt.isAfter(now));
    }

    public boolean isExpiredAt(LocalDateTime now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }
}


