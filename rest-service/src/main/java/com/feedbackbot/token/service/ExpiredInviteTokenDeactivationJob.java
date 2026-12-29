package com.feedbackbot.token.service;

import com.feedbackbot.dao.InviteTokenDAO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExpiredInviteTokenDeactivationJob {

    private final InviteTokenDAO inviteTokenDAO;

    @Scheduled(fixedDelayString = "${app.invite-token.expiry-check-interval-ms:60000}")
    public void deactivateExpiredTokens() {
        int updated = inviteTokenDAO.deactivateExpiredTokens(LocalDateTime.now());
        if (updated > 0) {
            log.info("Deactivated {} expired invite token(s)", updated);
        }
    }
}
