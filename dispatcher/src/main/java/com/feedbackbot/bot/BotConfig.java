package com.feedbackbot.bot;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.meta.api.methods.updates.SetWebhook;

import java.net.URI;

@Slf4j
@Configuration
public class BotConfig {

    @Bean
    public ApplicationRunner registerWebhook(
            @Value("${telegram.bot.token}") String token,
            @Value("${bot.webhook-url}") String webhookUrl,
            @Value("${bot.webhook-secret}") String webhookSecret
    ) {
        return args -> {
            URI parsedWebhookUrl = URI.create(webhookUrl);
            boolean secretConfigured = StringUtils.hasText(webhookSecret);
            if (!"https".equalsIgnoreCase(parsedWebhookUrl.getScheme())
                    || parsedWebhookUrl.getHost() == null
                    || (secretConfigured && !webhookSecret.matches("[A-Za-z0-9_-]{1,256}"))) {
                throw new IllegalStateException("Webhook requires a public HTTPS URL and, when configured, a valid Telegram secret token");
            }
            var client = new OkHttpTelegramClient(token);
            var requestBuilder = SetWebhook.builder().url(webhookUrl);
            if (secretConfigured) {
                requestBuilder.secretToken(webhookSecret);
            } else {
                log.warn("Telegram webhook is configured without a secret token");
            }
            var request = requestBuilder.build();
            client.execute(request);
            log.info("Telegram webhook configured");
        };
    }
}
