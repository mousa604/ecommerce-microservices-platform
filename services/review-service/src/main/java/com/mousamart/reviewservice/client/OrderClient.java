package com.mousamart.reviewservice.client;

import com.mousamart.reviewservice.dto.OrderResponse;

import org.springframework.beans.factory.annotation.Value;

import org.springframework.http.HttpHeaders;

import org.springframework.stereotype.Component;

import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import org.springframework.web.server.ResponseStatusException;

import org.springframework.http.HttpStatus;

@Component
public class OrderClient {

    private final RestClient restClient;

    public OrderClient(
            RestClient.Builder builder,
            @Value("${app.clients.order-base-url}") String baseUrl
    ) {

        this.restClient = builder
                .baseUrl(baseUrl)
                .build();
    }

    public OrderResponse getOrder(
            Long orderId,
            String accessToken
    ) {

        try {

            return restClient.get()
                    .uri("/api/v1/orders/{orderId}", orderId)
                    .header(
                            HttpHeaders.AUTHORIZATION,
                            "Bearer " + accessToken
                    )
                    .retrieve()
                    .body(OrderResponse.class);

        } catch (HttpClientErrorException.NotFound exception) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Order not found"
            );

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to verify order with Order Service"
            );
        }
    }
}