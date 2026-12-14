package com.mousamart.cartservice.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class CatalogClient {

    private final RestClient restClient;

    public CatalogClient(
            RestClient.Builder builder,
            @Value("${app.clients.catalog-base-url:http://localhost:8082}") String baseUrl) {

        this.restClient = builder
                .baseUrl(baseUrl)
                .build();
    }

    /**
     * Public endpoint: returns only ACTIVE products in active categories,
     * otherwise 404 (HttpClientErrorException.NotFound).
     */
    public ProductInfo getPublishedProduct(Long productId) {

        return restClient.get()
                .uri("/api/v1/products/{id}", productId)
                .retrieve()
                .body(ProductInfo.class);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ProductInfo(
            Long id,
            String status
    ) {
    }
}