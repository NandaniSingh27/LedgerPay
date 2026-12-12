package com.niteshmishra.payflow.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class WebhookEventListener {

    private final WebhookDeliveryService webhookDeliveryService;

    public WebhookEventListener(WebhookDeliveryService webhookDeliveryService) {
        this.webhookDeliveryService = webhookDeliveryService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onWebhookEventCreated(WebhookEventCreatedEvent event) {
        webhookDeliveryService.deliverWebhook(event.getWebhookEventId());
    }
}