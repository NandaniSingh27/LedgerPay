package com.niteshmishra.payflow.service;

import com.niteshmishra.payflow.config.HmacSigner;
import com.niteshmishra.payflow.entity.WebhookEvent;
import com.niteshmishra.payflow.entity.WebhookStatus;
import com.niteshmishra.payflow.repository.WebhookEventRepository;
import tools.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.Map;

@Service
public class WebhookDeliveryService {

    private final WebhookEventRepository webhookEventRepository;
    private final HmacSigner hmacSigner;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public WebhookDeliveryService(WebhookEventRepository webhookEventRepository,
                                  HmacSigner hmacSigner,
                                  ObjectMapper objectMapper) {
        this.webhookEventRepository = webhookEventRepository;
        this.hmacSigner = hmacSigner;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.create();
    }

    @Async("webhookTaskExecutor")
    @CircuitBreaker(name = "webhookDelivery", fallbackMethod = "onDeliveryUnavailable")
    public void deliverWebhook(Long webhookEventId) {
        WebhookEvent event = webhookEventRepository.findById(webhookEventId)
                .orElseThrow(() -> new IllegalStateException(
                        "WebhookEvent not found with id " + webhookEventId));

        String webhookUrl = event.getTransaction().getMerchant().getWebhookUrl();
        String webhookSecret = event.getTransaction().getMerchant().getWebhookSecret();

        if (webhookUrl == null || webhookUrl.isBlank()) {
            return;
        }

        Map<String, Object> payload = Map.of(
                "transactionId", event.getTransaction().getId(),
                "status", event.getTransaction().getStatus().toString(),
                "amount", event.getTransaction().getAmount(),
                "currency", event.getTransaction().getCurrency()
        );

        try {
            String payloadJson = objectMapper.writeValueAsString(payload);
            String signature = hmacSigner.sign(payloadJson, webhookSecret);

            restClient.post()
                    .uri(webhookUrl)
                    .header("X-PayFlow-Signature", signature)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(payloadJson)
                    .retrieve()
                    .toBodilessEntity();

            event.setStatus(WebhookStatus.DELIVERED);
            event.setLastAttemptAt(LocalDateTime.now());
            webhookEventRepository.save(event);

        } catch (Exception e) {
            event.setStatus(WebhookStatus.FAILED);
            event.setRetryCount(event.getRetryCount() + 1);
            event.setLastAttemptAt(LocalDateTime.now());
            webhookEventRepository.save(event);
            throw e;
        }
    }

    private void onDeliveryUnavailable(Long webhookEventId, Throwable throwable) {
        webhookEventRepository.findById(webhookEventId).ifPresent(event -> {
            event.setStatus(WebhookStatus.FAILED);
            event.setLastAttemptAt(LocalDateTime.now());
            webhookEventRepository.save(event);
        });
    }
}