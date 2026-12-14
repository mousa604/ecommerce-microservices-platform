package com.mousamart.orderservice.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

@Component
public class PaymentClient {

    private final RestClient restClient;
    private final String internalKey;

    public PaymentClient(
            RestClient.Builder builder,
            @Value("${app.clients.payment-base-url}") String baseUrl,
            @Value("${app.security.internal-service-key}") String internalKey) {

        this.restClient = builder
                .baseUrl(baseUrl)
                .build();

        this.internalKey = internalKey;
    }

    public void createPayment(
            Long orderId,
            String accountId,
            BigDecimal amount,
            String currency) {

        CreatePaymentRequest request = new CreatePaymentRequest(
                orderId,
                accountId,
                amount,
                currency
        );

        restClient.post()
                .uri("/internal/v1/payments")
                .header("X-Internal-Service-Key", internalKey)
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }

    private record CreatePaymentRequest(
            Long orderId,
            String accountId,
            BigDecimal amount,
            String currency
    ) {
    }
}