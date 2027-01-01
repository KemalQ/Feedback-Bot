package com.feedbackbot.feedback.dto;

import com.feedbackbot.enums.UserRole;
import com.feedbackbot.enums.Sentiment;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FeedbackResponseDto {

    private Long id;

    //  AppUser
    private String branch;
    private UserRole role;


    private String text;
    private Sentiment sentiment;
    private Integer criticality;
    private String resolution;
    private String googleDocRowId;
    private String trelloCardId;
    private Boolean isProcessed;
    private String googleSheetsStatus;
    private String trelloStatus;
    private Integer googleSheetsAttempts;
    private Integer trelloAttempts;
    private String analysisStatus;
    private Integer analysisAttempts;
    private LocalDateTime createdAt;
    private String adminResolution;
    private LocalDateTime resolvedAt;
    private Long resolvedByAdminId;
}
