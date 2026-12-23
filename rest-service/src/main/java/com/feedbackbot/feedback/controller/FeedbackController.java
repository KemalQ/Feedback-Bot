package com.feedbackbot.feedback.controller;

import com.feedbackbot.entity.PageResponse;
import com.feedbackbot.feedback.service.FeedbackService;
import com.feedbackbot.feedback.dto.FeedbackFilterRequest;
import com.feedbackbot.feedback.dto.FeedbackResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/feedbacks")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/")
    public RedirectView redirectWithTrailingSlash() {
        return new RedirectView("/admin/feedbacks");
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public PageResponse<FeedbackResponseDto> getAll(
            @ModelAttribute FeedbackFilterRequest filter,   // record instead of 5 @RequestParam
            @PageableDefault Pageable pageable) {
        log.info("Getting all feedbacks page: {}, size: {}", pageable.getPageNumber(), pageable.getPageSize());
        Page<FeedbackResponseDto> page = feedbackService.findAll(filter, pageable);
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id}")
    public ResponseEntity<FeedbackResponseDto> getSpecificFeedback(@PathVariable Long id) {
        log.info("Getting feedback for id: {}", id);
        return ResponseEntity.ok(feedbackService.findById(id));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/resolve")
    public ResponseEntity<com.feedbackbot.feedback.dto.AdminResolvedDto> resolveFeedback(
            @PathVariable Long id, @Valid @RequestBody ResolveFeedbackRequest request,
            Authentication authentication) {
        log.info("Resolving feedback id={} by admin={}", id, authentication.getName());
        return ResponseEntity.ok(feedbackService.markResolved(id, request.resolution(), authentication.getName()));
    }

    public record ResolveFeedbackRequest(@NotBlank @Size(max = 5000) String resolution) {}
}
