package com.mousamart.catalogservice.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class SellerClient {

    private final RestClient restClient;

    public SellerClient(
            RestClient.Builder builder,
            @Value("${app.clients.seller-base-url}") String baseUrl) {

        this.restClient = builder
                .baseUrl(baseUrl)
                .build();
    }

    public SellerProfile getCurrentSeller(String accessToken) {

        return restClient.get()
                .uri("/api/v1/sellers/me")
                .header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + accessToken
                )
                .retrieve()
                .body(SellerProfile.class);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SellerProfile(
            Long id,
            String status
    ) {
    }
}