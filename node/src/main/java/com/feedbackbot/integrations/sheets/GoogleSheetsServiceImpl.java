package com.feedbackbot.integrations.sheets;

import com.feedbackbot.entity.AppUser;
import com.feedbackbot.entity.FeedbackMessage;
import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.model.ValueRange;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Service
public class GoogleSheetsServiceImpl implements GoogleSheetsService {
    private final Sheets sheetsService;

    @Value("${google.sheets.spreadsheet-id}")
    private String spreadsheetId;

    @Value("${google.sheets.range:A:H}")
    private String range;

    @Value("${google.sheets.idempotency-range:H:H}")
    private String idempotencyRange;

    public GoogleSheetsServiceImpl(Sheets sheetsService) {
        this.sheetsService = sheetsService;
    }

    @Override
    public String appendFeedbackRow(FeedbackMessage feedback, AppUser user) {
        try {
            var existingRows = sheetsService.spreadsheets().values()
                    .get(spreadsheetId, idempotencyRange)
                    .execute()
                    .getValues();
            if (existingRows != null) {
                for (int index = 0; index < existingRows.size(); index++) {
                    List<Object> existingRow = existingRows.get(index);
                    if (!existingRow.isEmpty() && matchesFeedbackId(existingRow.get(0), feedback.getId())) {
                        return "H" + (index + 1);
                    }
                }
            }

            String timestamp = feedback.getCreatedAt() != null
                    ? feedback.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                    : "N/A";

            List<Object> row = List.of(
                    timestamp,
                    user.getBranch() != null ? user.getBranch() : "N/A",
                    user.getRole() != null ? user.getRole().name() : "N/A",
                    feedback.getSentiment() != null ? feedback.getSentiment().name() : "N/A",
                    feedback.getCriticality() != null ? feedback.getCriticality() : 0,
                    feedback.getResolution() != null ? feedback.getResolution() : "N/A",
                    feedback.getText(),
                    feedback.getId()
            );

            ValueRange body = new ValueRange().setValues(List.of(row));

            var response = sheetsService.spreadsheets().values()
                    .append(spreadsheetId, range, body)
                    .setValueInputOption("RAW")
                    .setInsertDataOption("INSERT_ROWS")
                    .execute();

            String updateRange = response.getUpdates() != null
                    ? response.getUpdates().getUpdatedRange()
                    : null;

            log.info("✅ Google Sheets row appended: feedbackId={}, criticality={}",
                    feedback.getId(), feedback.getCriticality());

            return updateRange;

        } catch (Exception e) {
            log.error("❌ Failed to deliver feedback id={} to Google Sheets ({})",
                    feedback.getId(), e.getClass().getSimpleName());
            return null; // don't throw exception — don't block the main flow
        }
    }

    private boolean matchesFeedbackId(Object value, Long feedbackId) {
        if (value instanceof Number number) {
            return number.longValue() == feedbackId;
        }
        return String.valueOf(value).equals(String.valueOf(feedbackId));
    }
}
