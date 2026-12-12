package com.niteshmishra.payflow.service;

public class WebhookEventCreatedEvent {
    private final Long webhookEventId;

    public WebhookEventCreatedEvent(Long webhookEventId) {
        this.webhookEventId = webhookEventId;
    }

    public Long getWebhookEventId() {
        return webhookEventId;
    }
}