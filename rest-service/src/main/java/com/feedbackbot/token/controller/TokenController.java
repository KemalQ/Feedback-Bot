package com.feedbackbot.token.controller;

import com.feedbackbot.entity.PageResponse;
import com.feedbackbot.token.service.InviteTokenService;
import com.feedbackbot.token.dto.InviteTokenCreateRequest;
import com.feedbackbot.token.dto.InviteTokenResponseDto;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.servlet.view.RedirectView;

import java.net.URI;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/tokens")
public class TokenController {

    private final InviteTokenService inviteTokenService;

    public TokenController(InviteTokenService inviteTokenService) {
        this.inviteTokenService = inviteTokenService;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/")
    public RedirectView redirectWithTrailingSlash() {
        return new RedirectView("/admin/tokens");
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public PageResponse<InviteTokenResponseDto> getTokens(Pageable pageable) {
        log.info("Getting all invite tokens page: {}, size: {}", pageable.getPageNumber(), pageable.getPageSize());
        Page<InviteTokenResponseDto> page = inviteTokenService.getAll(pageable);
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<InviteTokenResponseDto> createToken(@Valid @RequestBody InviteTokenCreateRequest request,
                                                               Authentication authentication){
        InviteTokenResponseDto savedToken = inviteTokenService.createToken(request.getBranch(), authentication.getName());

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(savedToken.getId())
                .toUri();

        log.info("Creating invite token id={} for branch={}", savedToken.getId(), savedToken.getBranch());

        return ResponseEntity.created(location).body(savedToken);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteInviteToken(@PathVariable Long id){
        inviteTokenService.deleteToken(id);
        log.info("Invite Token deleted! id = {}", id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<InviteTokenResponseDto> deactivateInviteToken(@PathVariable Long id) {
        return ResponseEntity.ok(inviteTokenService.deactivateToken(id));
    }

}
