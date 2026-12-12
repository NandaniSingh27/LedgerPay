package com.niteshmishra.payflow.service;

import com.niteshmishra.payflow.entity.WebhookEvent;
import com.niteshmishra.payflow.entity.WebhookStatus;
import com.niteshmishra.payflow.repository.WebhookEventRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class WebhookRetryScheduler {

    private static final int MAX_RETRIES = 5;

    private final WebhookEventRepository webhookEventRepository;
    private final WebhookDeliveryService webhookDeliveryService;

    public WebhookRetryScheduler(WebhookEventRepository webhookEventRepository,
                                 WebhookDeliveryService webhookDeliveryService) {
        this.webhookEventRepository = webhookEventRepository;
        this.webhookDeliveryService = webhookDeliveryService;
    }

    @Scheduled(fixedDelay = 60000)
    public void retryFailedWebhooks() {
        List<WebhookEvent> failedEvents = webhookEventRepository.findByStatus(WebhookStatus.FAILED);

        for (WebhookEvent event : failedEvents) {
            if (event.getRetryCount() >= MAX_RETRIES) {
                continue;
            }

            if (isDueForRetry(event)) {
                webhookDeliveryService.deliverWebhook(event.getId());
            }
        }
    }

    private boolean isDueForRetry(WebhookEvent event) {
        if (event.getLastAttemptAt() == null) {
            return true;
        }

        long backoffMinutes = (long) Math.pow(2, event.getRetryCount() - 1);
        LocalDateTime nextEligibleTime = event.getLastAttemptAt().plusMinutes(backoffMinutes);

        return LocalDateTime.now().isAfter(nextEligibleTime);
    }
}