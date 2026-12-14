package com.mousamart.paymentservice.client;

import com.mousamart.paymentservice.dto.PaymentDtos.OrderPaymentResultRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class OrderClient {

    private final RestClient restClient;
    private final String internalKey;

    public OrderClient(
            RestClient.Builder builder,
            @Value("${app.clients.order-base-url}") String baseUrl,
            @Value("${app.security.internal-service-key}") String internalKey) {

        this.restClient = builder
                .baseUrl(baseUrl)
                .build();

        this.internalKey = internalKey;
    }

    public void sendPaymentResult(
            Long orderId,
            OrderPaymentResultRequest request) {

        restClient.post()
                .uri(
                        "/api/v1/orders/internal/{orderId}/payment-result",
                        orderId
                )
                .header("X-Internal-Service-Key", internalKey)
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }
}