package com.feedbackbot.entity;

import com.feedbackbot.enums.Sentiment;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Setter
@Getter
@EqualsAndHashCode(exclude = "id")
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "feedback_message")
public class FeedbackMessage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(name = "text", nullable = false, columnDefinition = "TEXT")
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(name = "sentiment")
    private Sentiment sentiment;

    // 1 = min, 5 = critical
    @Column(name = "criticality")
    private Integer criticality;

    @Column(name = "resolution", columnDefinition = "TEXT")
    private String resolution;

    // ID in Google Docs — to find message in google docs
    @Column(name = "google_doc_row_id")
    private String googleDocRowId;

    // ID cards in Trello (only if criticality >= 4)
    @Column(name = "trello_card_id")
    private String trelloCardId;

    @Column(name = "google_sheets_status", nullable = false, length = 32)
    @Builder.Default
    private String googleSheetsStatus = "PENDING";

    @Column(name = "trello_status", nullable = false, length = 32)
    @Builder.Default
    private String trelloStatus = "PENDING";

    @Column(name = "google_sheets_attempts", nullable = false)
    @Builder.Default
    private Integer googleSheetsAttempts = 0;

    @Column(name = "trello_attempts", nullable = false)
    @Builder.Default
    private Integer trelloAttempts = 0;

    @Column(name = "analysis_status", nullable = false, length = 32)
    @Builder.Default
    private String analysisStatus = "PENDING";

    @Column(name = "analysis_attempts", nullable = false)
    @Builder.Default
    private Integer analysisAttempts = 0;

    @Column(name = "is_processed", nullable = false)
    @Builder.Default
    private Boolean isProcessed = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "admin_resolution", columnDefinition = "TEXT")
    private String adminResolution;

    @Column(name = "resolved_by_admin_id")
    private Long resolvedByAdminId;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}
