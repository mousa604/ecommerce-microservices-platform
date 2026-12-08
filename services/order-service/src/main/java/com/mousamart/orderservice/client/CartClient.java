package com.mousamart.orderservice.client;

import com.mousamart.orderservice.dto.OrderDtos.CartResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class CartClient {

    private final RestClient restClient;

    public CartClient(
            RestClient.Builder builder,
            @Value("${app.clients.cart-base-url}") String baseUrl) {

        this.restClient = builder
                .baseUrl(baseUrl)
                .build();
    }

    public CartResponse getCart(String accessToken) {

        return restClient.get()
                .uri("/api/v1/cart")
                .header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + accessToken
                )
                .retrieve()
                .body(CartResponse.class);
    }

    public void clearCart(String accessToken) {

        restClient.delete()
                .uri("/api/v1/cart")
                .header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + accessToken
                )
                .retrieve()
                .toBodilessEntity();
    }
}