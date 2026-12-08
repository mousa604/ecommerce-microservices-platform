package com.mousamart.orderservice.client;

import com.mousamart.orderservice.dto.OrderDtos.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class InventoryClient {

    private final RestClient restClient;
    private final String internalKey;

    public InventoryClient(
            RestClient.Builder builder,
            @Value("${app.clients.inventory-base-url}") String baseUrl,
            @Value("${app.security.internal-service-key}") String internalKey) {

        this.restClient = builder
                .baseUrl(baseUrl)
                .build();

        this.internalKey = internalKey;
    }

    public InventoryReservationResponse reserve(
            InventoryReserveRequest request) {

        return restClient.post()
                .uri("/api/v1/inventory/internal/v1/inventory/reservations")
                .header("X-Internal-Service-Key", internalKey)
                .body(request)
                .retrieve()
                .body(InventoryReservationResponse.class);
    }

    public void release(String reservationKey) {

        restClient.post()
                .uri(
                        "/api/v1/inventory/internal/v1/inventory/reservations/{key}/release",
                        reservationKey
                )
                .header("X-Internal-Service-Key", internalKey)
                .retrieve()
                .toBodilessEntity();
    }

    public void commit(String reservationKey) {

        restClient.post()
                .uri(
                        "/api/v1/inventory/internal/v1/inventory/reservations/{key}/commit",
                        reservationKey
                )
                .header("X-Internal-Service-Key", internalKey)
                .retrieve()
                .toBodilessEntity();
    }
}