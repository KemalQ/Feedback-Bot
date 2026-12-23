package com.feedbackbot.token.service;

import com.feedbackbot.token.dto.InviteTokenCreateRequest;
import com.feedbackbot.token.dto.InviteTokenResponseDto;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;


public interface InviteTokenService {
    /// READ
    Page<InviteTokenResponseDto> getAll(Pageable pageable);

    /// CREATE
    InviteTokenResponseDto createToken(String branch, String createdBy);

    void deleteToken(Long id);

    InviteTokenResponseDto deactivateToken(Long id);

    String generateToken();

}
