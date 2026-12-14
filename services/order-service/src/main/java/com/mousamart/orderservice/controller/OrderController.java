package com.mousamart.orderservice.controller;

import com.mousamart.orderservice.dto.OrderDtos.*;
import com.mousamart.orderservice.service.OrderService;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;

    @Value("${app.security.internal-service-key}")
    private String internalServiceKey;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // Checkout
    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse checkout(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Authorization") String authorization,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CheckoutRequest request) {

        String accessToken = authorization.substring(7);

        return orderService.checkout(
                jwt.getSubject(),
                accessToken,
                idempotencyKey,
                request
        );
    }

    // Get current user's orders
    @GetMapping
    public List<OrderResponse> getMyOrders(
            @AuthenticationPrincipal Jwt jwt) {

        return orderService.getMyOrders(jwt.getSubject());
    }

    // Get one order
    @GetMapping("/{orderId}")
    public OrderResponse getOrder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long orderId) {

        return orderService.getOrder(
                orderId,
                jwt.getSubject()
        );
    }

    private void validateInternalKey(String suppliedKey) {

        if (suppliedKey == null
                || suppliedKey.isBlank()
                || internalServiceKey == null
                || internalServiceKey.isBlank()
                || !java.security.MessageDigest.isEqual(
                internalServiceKey.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8
                ),
                suppliedKey.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8
                )
        )) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid internal service key"
            );
        }
    }

    @PostMapping("/internal/{orderId}/payment-result")
    public OrderResponse paymentResult(
            @RequestHeader(
                    value = "X-Internal-Service-Key",
                    required = false
            ) String key,
            @PathVariable Long orderId,
            @Valid @RequestBody PaymentResultRequest request) {

        validateInternalKey(key);

        return orderService.handlePaymentResult(orderId, request);
    }
}