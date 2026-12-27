package com.feedbackbot.token.service;

import com.feedbackbot.dao.InviteTokenDAO;
import com.feedbackbot.token.dto.InviteTokenCreateRequest;
import com.feedbackbot.token.dto.InviteTokenResponseDto;
import com.feedbackbot.entity.InviteToken;
import com.feedbackbot.exception.InviteTokenNotFoundException;
import com.feedbackbot.mapper.MapperUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Map;
import java.util.Base64;
import java.time.LocalDateTime;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class InviteTokenServiceImpl implements InviteTokenService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Map<String, String> SORT_PROPERTIES = Map.of(
            "branch", "branch",
            "isActive", "isActive",
            "is_active", "isActive",
            "createdAt", "createdAt",
            "created_at", "createdAt",
            "expiresAt", "expiresAt",
            "expires_at", "expiresAt",
            "used", "used",
            "createdBy", "createdBy",
            "created_by", "createdBy"
    );
    private final InviteTokenDAO inviteTokenDAO;
    private final MapperUtils inviteTokenMapper;

    public InviteTokenServiceImpl(InviteTokenDAO inviteTokenDAO, MapperUtils inviteTokenMapper) {
        this.inviteTokenDAO = inviteTokenDAO;
        this.inviteTokenMapper = inviteTokenMapper;
    }

    @Override
    public Page<InviteTokenResponseDto> getAll(Pageable pageable) {
        // Bring persisted status up to date before sorting and returning the admin list.
        inviteTokenDAO.deactivateExpiredTokens(LocalDateTime.now());
        Sort sort = Sort.by(pageable.getSort().stream().map(order -> {
            String property = SORT_PROPERTIES.get(order.getProperty());
            if (property == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Unsupported invite-token sort field: " + order.getProperty());
            }
            return new Sort.Order(order.getDirection(), property, order.getNullHandling());
        }).toList());
        Pageable normalizedPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
        return inviteTokenDAO.findAll(normalizedPageable).map(inviteTokenMapper::toInviteTokenResponseDto);
    }

    @Override
    @Transactional
    public InviteTokenResponseDto createToken(String branch, String createdBy) {
        LocalDateTime createdAt = LocalDateTime.now();
        InviteToken token = InviteToken.builder()
                .token(generateToken())
                .branch(branch.trim())
                .isActive(true)
                .used(false)
                .createdAt(createdAt)
                .expiresAt(createdAt.plusDays(3))
                .createdBy(createdBy)
                .build();
        InviteToken savedToken = inviteTokenDAO.save(token);
        log.info("Invite token created id={} branch={} expiresAt={}", savedToken.getId(), savedToken.getBranch(), savedToken.getExpiresAt());
        return inviteTokenMapper.toInviteTokenResponseDto(savedToken);
    }

    @Override
    public String generateToken() {
        byte[] bytes = new byte[24];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    @Override
    public InviteTokenResponseDto deactivateToken(Long id) {
        InviteToken token = inviteTokenDAO.findById(id)
                .orElseThrow(() -> new InviteTokenNotFoundException("Token not found with id: " + id));
        token.setActive(false);
        return inviteTokenMapper.toInviteTokenResponseDto(inviteTokenDAO.save(token));
    }

    @Override
    public void deleteToken(Long id) {
        if (!inviteTokenDAO.existsById(id)){
            throw new InviteTokenNotFoundException("Token not found with id: {}" + id);
        }
        else {
            inviteTokenDAO.deleteById(id);
            log.info("Token in id={} successfully deleted", id);
        }
    }
}
