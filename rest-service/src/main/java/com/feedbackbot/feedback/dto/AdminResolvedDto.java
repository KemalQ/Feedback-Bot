package com.feedbackbot.feedback.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class AdminResolvedDto {
    private Long id;
    private String resolution;
    private LocalDateTime resolvedAt;
    private Long resolvedByAdminId;
}
