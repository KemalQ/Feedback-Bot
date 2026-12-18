package com.feedbackbot.feedback.service;

import com.feedbackbot.dao.FeedbackMessageDAO;
import com.feedbackbot.dao.specification.FeedbackSpecifications;
import com.feedbackbot.feedback.dto.AdminResolvedDto;
import com.feedbackbot.feedback.dto.FeedbackFilterRequest;
import com.feedbackbot.feedback.dto.FeedbackResponseDto;
import com.feedbackbot.entity.FeedbackMessage;
import com.feedbackbot.exception.FeedbackNotFoundException;
import com.feedbackbot.mapper.MapperUtils;
import org.springframework.transaction.annotation.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import com.feedbackbot.auth.dao.AdminUserDAO;
import com.feedbackbot.exception.FeedbackAlreadyResolvedException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

@Slf4j
@Service
public class FeedbackServiceImpl implements FeedbackService {
    private final FeedbackMessageDAO feedbackMessageDAO;
    private final MapperUtils feedbackMapper;
    private final AdminUserDAO adminUserDAO;

    public FeedbackServiceImpl(FeedbackMessageDAO feedbackMessageDAO, MapperUtils feedbackMapper, AdminUserDAO adminUserDAO) {
        this.feedbackMessageDAO = feedbackMessageDAO;
        this.feedbackMapper = feedbackMapper;
        this.adminUserDAO = adminUserDAO;
    }

    @Override
    @Transactional(readOnly = true) // read only
    public Page<FeedbackResponseDto> findAll(FeedbackFilterRequest filter,// record
                                             Pageable pageable) {


        Specification<FeedbackMessage> spec = Specification
                .where(FeedbackSpecifications.hasBranch(filter.getBranch()))
                        .and(FeedbackSpecifications.hasRole(filter.getRole()))
                        .and(FeedbackSpecifications.hasCriticality(filter.getCriticality()))
                .and(FeedbackSpecifications.hasSentiment(filter.getSentiment()));

        return feedbackMessageDAO.findAll(spec, pageable).map(feedbackMapper::toFeedbackResponseDto);
    }

    @Override
    @Transactional(readOnly = true)// without it hibernate will not be able to read AppUser fields for FeedbackResponseDto
    public FeedbackResponseDto findById(Long id) {
        return feedbackMessageDAO.findById(id).map(feedbackMapper::toFeedbackResponseDto)
                .orElseThrow(()->new FeedbackNotFoundException("Feedback not found with id: " + id));
    }


    @Override
    @Transactional
    public AdminResolvedDto markResolved(Long id, String resolution, String adminUsername) {
        FeedbackMessage feedback = feedbackMessageDAO.findById(id)
                .orElseThrow(() -> new FeedbackNotFoundException("Feedback not found with id: " + id));
        if (feedback.getResolvedAt() != null) throw new FeedbackAlreadyResolvedException();
        Long adminId = adminUserDAO.findByUsername(adminUsername)
                .orElseThrow(() -> new IllegalStateException("Authenticated admin not found" )).getId();
        feedback.setAdminResolution(resolution.trim());
        feedback.setResolvedAt(LocalDateTime.now());
        feedback.setResolvedByAdminId(adminId);
        try {
            feedbackMessageDAO.saveAndFlush(feedback);
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new FeedbackAlreadyResolvedException();
        }
        log.info("Feedback resolved id={} by adminId={}", id, adminId);
        return new AdminResolvedDto(id, feedback.getAdminResolution(), feedback.getResolvedAt(), adminId);
    }
}
