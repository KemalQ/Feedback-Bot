package com.feedbackbot.bot;

import com.feedbackbot.entity.VoiceUpdateDto;
import com.feedbackbot.utils.MessageUtils;
import com.github.benmanes.caffeine.cache.Cache;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.File;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.Voice;

import java.util.UUID;

import static com.feedbackbot.module.RabbitQueue.*;

@Slf4j
@Component
public class UpdateProcessor {

    private final RabbitTemplate rabbitTemplate;
    private final TelegramBot telegramBot;
    private final MessageUtils messageUtils;
    private final Cache<Long, Boolean> processedUpdateIdsCache;
    @Value("${telegram.voice.max-duration-seconds:120}")
    private int maxVoiceDurationSeconds;
    @Value("${telegram.voice.max-size-bytes:10485760}")
    private long maxVoiceSizeBytes;

    public UpdateProcessor(RabbitTemplate rabbitTemplate, TelegramBot telegramBot, MessageUtils messageUtils, Cache<Long, Boolean> processedUpdateIdsCache) {
        this.rabbitTemplate = rabbitTemplate;
        this.telegramBot = telegramBot;
        this.messageUtils = messageUtils;
        this.processedUpdateIdsCache = processedUpdateIdsCache;
    }

    public void processUpdate(Update update) {
        if (update == null) {
            log.error("Received update is null");
            return;
        }

        Integer updateId = update.getUpdateId();
        if (updateId != null && processedUpdateIdsCache.asMap().putIfAbsent(updateId.longValue(), Boolean.TRUE) != null) {
            log.info("Duplicate update_id={} ignored", updateId);
            return;
        }

        try {
            if (update.hasCallbackQuery()) {
                processCallBackQuery(update);
            } else if (update.hasMessage() && update.getMessage().hasText()) {
                distributeMessageByType(update);
            } else if (update.hasMessage() && update.getMessage().hasVoice()) {
                distributeMessageByType(update);
            } else {
                log.warn("Unsupported Telegram update type ignored");
            }
        } catch (RuntimeException e) {
            if (updateId != null) {
                processedUpdateIdsCache.invalidate(updateId.longValue());
            }
            throw e;
        }
    }

    private void processCallBackQuery(Update update) {
        String callBackData = update.getCallbackQuery().getData();
        log.info("Callback received");

        rabbitTemplate.convertAndSend(
                DIRECT_EXCHANGE,
                TEXT_ROUTE,
                update,
                createCorrelationData());
    }

    private void distributeMessageByType(Update update){
        var message = update.getMessage();

        if (message.hasText()){
            processTextMessage(update);
            log.info("Text message received");
        }
        else if (message.hasVoice()){ /// For voice messages
            processVoiceMessage(update);
            log.info("Audio message received");
        }
        else{
            setUnsupportedMessageTypeView(update);
        }
    }



    private void setUnsupportedMessageTypeView(Update update) {
        var sendMessage = messageUtils.generateSendMessageWithText(update, "Unsupported message type!");
        setView(sendMessage);
    }
    public void setView(SendMessage sendMessage) {
        telegramBot.sendAnswerMessage(sendMessage);
    }

    private void processTextMessage(Update update) {
        String text = update.getMessage().getText();

        //message with token
        if (text.startsWith("/start ")){
            String token = text.substring(7).trim();
            log.info("Start command with invite token received");

            rabbitTemplate.convertAndSend(
                    DIRECT_EXCHANGE,
                    TEXT_ROUTE,
                    update,
                    message -> {
                        message.getMessageProperties().setHeader("invite_token", token);
                        return message;
                    },
                    createCorrelationData()
            );
            return;
        }

        /// Sending to direct queue
        //base text message
        rabbitTemplate.convertAndSend(
                DIRECT_EXCHANGE,
                TEXT_ROUTE,
                update,
                createCorrelationData());
    }

    private void processVoiceMessage(Update update) { /// For voice messages
        // Download audio file from Telegram
        Voice voice = update.getMessage().getVoice();
        String fileId = voice.getFileId();

        if (voice.getDuration() == null || voice.getDuration() > maxVoiceDurationSeconds
                || voice.getFileSize() == null || voice.getFileSize() > maxVoiceSizeBytes) {
            log.warn("Voice message rejected: duration or declared size exceeds configured limits");
            setView(messageUtils.generateSendMessageWithText(update,
                    "Voice messages must be at most 2 minutes and 10 MB. Please send a shorter recording."));
            return;
        }

        log.info("Voice message received: duration={}s, size={}bytes",
                voice.getDuration(), voice.getFileSize());
        try{
            //Step1 - Get file info
            GetFile getFileRequest = new GetFile(fileId);
            File telegramFile = telegramBot.executeGetFile(getFileRequest);
            String filePath = telegramFile.getFilePath();
            log.info("Telegram voice file metadata received");

            //Step 2 -Download audio file
            byte[] audioBytes = telegramBot.downloadFileBytes(filePath);
            if (audioBytes.length > maxVoiceSizeBytes) {
                log.warn("Voice message rejected after download: size exceeds configured limit");
                setView(messageUtils.generateSendMessageWithText(update,
                        "Voice messages must be at most 2 minutes and 10 MB. Please send a shorter recording."));
                return;
            }
            log.info("Download audio: {} bytes", audioBytes.length);

            //Step 3 - Create VoiceUpdateDto
            VoiceUpdateDto voiceUpdateDto = new VoiceUpdateDto(
                    update,
                    audioBytes,
                    voice.getDuration(),
                    voice.getMimeType());

            //Step 4 - sending to queue
            rabbitTemplate.convertAndSend(
                    DIRECT_EXCHANGE,
                    VOICE_ROUTE,
                    voiceUpdateDto,
                    createCorrelationData()
            );
            log.info("Voice DTO sent to queue successfully");
        } catch (Exception e){
            log.error("Failed to process voice message ({}); update will be reported to the user", e.getClass().getSimpleName());
            setView(messageUtils.generateSendMessageWithText(update,
                    "❌ Failed to process voice message, Please try again"));
        }


    }

    private CorrelationData createCorrelationData() {
        return new CorrelationData(UUID.randomUUID().toString());
    }
}
