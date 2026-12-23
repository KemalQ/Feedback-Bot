package com.feedbackbot.token.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/// getting invite token from admin panel
@Data
public class InviteTokenCreateRequest {

    @NotBlank
    @Size(max = 255)
    private String branch;// Filial
}
