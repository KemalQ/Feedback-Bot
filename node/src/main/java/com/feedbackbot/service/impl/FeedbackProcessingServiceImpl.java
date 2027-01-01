package com.feedbackbot.service.impl;

import com.feedbackbot.dao.FeedbackMessageDAO;
import com.feedbackbot.dto.FullAiResponse;
import com.feedbackbot.entity.AppUser;
import com.feedbackbot.entity.FeedbackMessage;
import com.feedbackbot.integrations.ai.SpringAIAnalysisService;
import com.feedbackbot.integrations.sheets.GoogleSheetsService;
import com.feedbackbot.integrations.trello.TrelloService;
import com.feedbackbot.service.FeedbackProcessingService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class FeedbackProcessingServiceImpl implements FeedbackProcessingService {
    private static final int MAX_DELIVERY_ATTEMPTS = 5;
    private static final int MAX_ANALYSIS_ATTEMPTS = 5;
    private final SpringAIAnalysisService springAIAnalysisService;
    private final FeedbackMessageDAO feedbackMessageDAO;
    private final GoogleSheetsService googleSheetsService;
    private final TrelloService trelloService;
    @PersistenceContext
    private EntityManager entityManager;

    public FeedbackProcessingServiceImpl(SpringAIAnalysisService springAIAnalysisService, FeedbackMessageDAO feedbackMessageDAO,
                                         GoogleSheetsService googleSheetsService, TrelloService trelloService) {
        this.springAIAnalysisService = springAIAnalysisService;
        this.feedbackMessageDAO = feedbackMessageDAO;
        this.googleSheetsService = googleSheetsService;
        this.trelloService = trelloService;
    }

    @Override
    public synchronized String process(String feedbackText, AppUser appUser) {
        FeedbackMessage feedback = FeedbackMessage.builder()
                .user(appUser)
                .text(feedbackText)
                .isProcessed(false)
                .googleSheetsStatus("PENDING")
                .trelloStatus("PENDING")
                .googleSheetsAttempts(0)
                .trelloAttempts(0)
                .analysisStatus("PENDING")
                .analysisAttempts(0)
                .build();   // could use mapper but

        feedback = feedbackMessageDAO.save(feedback);

        log.info("Feedback saved: id={}", feedback.getId());
        return analyzeAndContinue(feedback, appUser);
    }

    @Scheduled(fixedDelayString = "${feedback.delivery.retry-delay-ms:60000}")
    @Transactional
    public synchronized void retryPendingIntegrations() {
        entityManager.createQuery("select feedback from FeedbackMessage feedback join fetch feedback.user " +
                        "where feedback.analysisStatus = 'PENDING' order by feedback.id", FeedbackMessage.class)
                .setMaxResults(100)
                .getResultList()
                .forEach(feedback -> analyzeAndContinue(feedback, feedback.getUser()));
        entityManager.createQuery("select feedback from FeedbackMessage feedback join fetch feedback.user " +
                        "where feedback.analysisStatus = 'ANALYZED' and feedback.isProcessed = false " +
                        "order by feedback.id", FeedbackMessage.class)
                .setMaxResults(100)
                .getResultList()
                .forEach(feedback -> deliverPendingIntegrations(feedback, feedback.getUser()));
    }

    private String analyzeAndContinue(FeedbackMessage feedback, AppUser appUser) {
        int attempts = feedback.getAnalysisAttempts() + 1;
        feedback.setAnalysisAttempts(attempts);
        feedback = feedbackMessageDAO.save(feedback);

        FullAiResponse aiResponse;
        try {
            aiResponse = springAIAnalysisService.analyze(feedback.getText());
        } catch (RuntimeException e) {
            log.warn("AI analysis failed for feedback id={} (attempt {}/{}, {})",
                    feedback.getId(), attempts, MAX_ANALYSIS_ATTEMPTS, e.getClass().getSimpleName());
            aiResponse = null;
        }

        if (aiResponse == null || !aiResponse.isProcessed()) {
            if (attempts >= MAX_ANALYSIS_ATTEMPTS) {
                feedback.setAnalysisStatus("RETRY_EXHAUSTED");
                feedback.setGoogleSheetsStatus("NOT_REQUIRED");
                feedback.setTrelloStatus("NOT_REQUIRED");
                feedback.setIsProcessed(true);
            }
            feedbackMessageDAO.save(feedback);
            return "Your feedback has been saved. Analysis is temporarily unavailable; an administrator can review it.\n" +
                    "Feedback ID: " + feedback.getId();
        }

        if (!aiResponse.isRelevant()) {
            feedbackMessageDAO.delete(feedback);
            return "Please send relevant feedback about your work or workplace conditions.";
        }

        feedback.setSentiment(aiResponse.getSentiment());
        feedback.setCriticality(aiResponse.getCriticality());
        feedback.setResolution(aiResponse.getResolution());
        feedback.setAnalysisStatus("ANALYZED");
        feedback.setTrelloStatus(aiResponse.getCriticality() >= 4 ? "PENDING" : "NOT_REQUIRED");
        feedback = feedbackMessageDAO.save(feedback);
        deliverPendingIntegrations(feedback, appUser);
        return buildUserResponse(aiResponse, feedback.getId());
    }

    private void deliverPendingIntegrations(FeedbackMessage feedback, AppUser appUser) {
        if ("ANALYZED".equals(feedback.getAnalysisStatus()) && "PENDING".equals(feedback.getGoogleSheetsStatus())) {
            int attempts = feedback.getGoogleSheetsAttempts() + 1;
            feedback.setGoogleSheetsAttempts(attempts);
            feedback = feedbackMessageDAO.save(feedback);
            try {
                String rowRef = googleSheetsService.appendFeedbackRow(feedback, appUser);
                if (rowRef != null) {
                    feedback.setGoogleDocRowId(rowRef);
                    feedback.setGoogleSheetsStatus("DELIVERED");
                } else if (attempts >= MAX_DELIVERY_ATTEMPTS) {
                    feedback.setGoogleSheetsStatus("RETRY_EXHAUSTED");
                }
            } catch (RuntimeException e) {
                log.warn("Google Sheets delivery failed for feedback id={} (attempt {}/{}, {})",
                        feedback.getId(), attempts, MAX_DELIVERY_ATTEMPTS, e.getClass().getSimpleName());
                if (attempts >= MAX_DELIVERY_ATTEMPTS) feedback.setGoogleSheetsStatus("RETRY_EXHAUSTED");
            }
            feedback = feedbackMessageDAO.save(feedback);
        }

        if ("ANALYZED".equals(feedback.getAnalysisStatus()) && "PENDING".equals(feedback.getTrelloStatus())) {
            int attempts = feedback.getTrelloAttempts() + 1;
            feedback.setTrelloAttempts(attempts);
            feedback = feedbackMessageDAO.save(feedback);
            try {
                String cardId = trelloService.createCardIfCritical(feedback, appUser);
                if (cardId != null) {
                    feedback.setTrelloCardId(cardId);
                    feedback.setTrelloStatus("DELIVERED");
                } else if (attempts >= MAX_DELIVERY_ATTEMPTS) {
                    feedback.setTrelloStatus("RETRY_EXHAUSTED");
                }
            } catch (RuntimeException e) {
                log.warn("Trello delivery failed for feedback id={} (attempt {}/{}, {})",
                        feedback.getId(), attempts, MAX_DELIVERY_ATTEMPTS, e.getClass().getSimpleName());
                if (attempts >= MAX_DELIVERY_ATTEMPTS) feedback.setTrelloStatus("RETRY_EXHAUSTED");
            }
            feedback = feedbackMessageDAO.save(feedback);
        }

        boolean terminal = "ANALYZED".equals(feedback.getAnalysisStatus())
                && !"PENDING".equals(feedback.getGoogleSheetsStatus())
                && !"PENDING".equals(feedback.getTrelloStatus());
        feedback.setIsProcessed(terminal);
        feedbackMessageDAO.save(feedback);
    }

    private String buildUserResponse(FullAiResponse analysis, Long feedbackId) {
        String emoji = switch (analysis.getSentiment()){
            case POSITIVE -> "😊";
            case NEUTRAL  -> "📝";
            case NEGATIVE -> "⚠️";
        };

        return String.format(
                "%s Your feedback has been received and logged anonymously. " +
                        "Feedback ID: %d",
                emoji, feedbackId
        );
    }
}
