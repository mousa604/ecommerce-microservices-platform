package com.mousamart.cartservice.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class InventoryClient {

    private final RestClient restClient;

    public InventoryClient(
            RestClient.Builder builder,
            @Value("${app.clients.inventory-base-url:http://localhost:8083}") String baseUrl) {

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    public StockInfo getStock(Long productId) {

        return restClient.get()
                .uri("/api/v1/inventory/{productId}", productId)
                .retrieve()
                .body(StockInfo.class);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record StockInfo(
            Long productId,
            Integer availableQuantity
    ) {
    }
}