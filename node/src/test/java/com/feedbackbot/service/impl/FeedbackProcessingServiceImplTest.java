package com.feedbackbot.service.impl;

import com.feedbackbot.dao.FeedbackMessageDAO;
import com.feedbackbot.dto.FullAiResponse;
import com.feedbackbot.entity.AppUser;
import com.feedbackbot.entity.FeedbackMessage;
import com.feedbackbot.enums.Sentiment;
import com.feedbackbot.integrations.ai.SpringAIAnalysisService;
import com.feedbackbot.integrations.sheets.GoogleSheetsService;
import com.feedbackbot.integrations.trello.TrelloService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FeedbackProcessingServiceImplTest {

    @Test
    void repliesWithSentimentEmojiAcknowledgementAndDatabaseIdOnly() {
        SpringAIAnalysisService aiService = mock(SpringAIAnalysisService.class);
        FeedbackMessageDAO feedbackDAO = mock(FeedbackMessageDAO.class);
        GoogleSheetsService sheetsService = mock(GoogleSheetsService.class);
        TrelloService trelloService = mock(TrelloService.class);
        FeedbackProcessingServiceImpl service = new FeedbackProcessingServiceImpl(
                aiService, feedbackDAO, sheetsService, trelloService);

        when(aiService.analyze("test feedback")).thenReturn(FullAiResponse.builder()
                .isProcessed(true)
                .isRelevant(true)
                .sentiment(Sentiment.NEUTRAL)
                .criticality(5)
                .resolution("internal analysis details")
                .build());
        when(feedbackDAO.save(any(FeedbackMessage.class))).thenAnswer(invocation -> {
            FeedbackMessage saved = invocation.getArgument(0);
            saved.setId(721L);
            return saved;
        });
        when(sheetsService.appendFeedbackRow(any(FeedbackMessage.class), any(AppUser.class))).thenReturn(null);
        when(trelloService.createCardIfCritical(any(FeedbackMessage.class), any(AppUser.class))).thenReturn(null);

        String response = service.process("test feedback", AppUser.builder().branch("North Branch").build());

        assertEquals("📝 Your feedback has been received and logged anonymously.\nFeedback ID: 721", response);
    }
}
