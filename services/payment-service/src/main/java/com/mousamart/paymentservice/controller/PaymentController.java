package com.mousamart.paymentservice.controller;

import com.mousamart.paymentservice.dto.PaymentDtos.*;
import com.mousamart.paymentservice.service.PaymentService;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@RestController
public class PaymentController {

    private final PaymentService paymentService;
    private final String internalServiceKey;

    public PaymentController(
            PaymentService paymentService,
            @Value("${app.security.internal-service-key}")
            String internalServiceKey) {

        this.paymentService = paymentService;
        this.internalServiceKey = internalServiceKey;
    }

    private void validateInternalKey(String suppliedKey) {

        if (suppliedKey == null
                || suppliedKey.isBlank()
                || internalServiceKey == null
                || internalServiceKey.isBlank()
                || !MessageDigest.isEqual(
                internalServiceKey.getBytes(StandardCharsets.UTF_8),
                suppliedKey.getBytes(StandardCharsets.UTF_8)
        )) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid internal service key"
            );
        }
    }

    // Order Service creates the payment.
    @PostMapping("/internal/v1/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse createPayment(
            @RequestHeader(
                    value = "X-Internal-Service-Key",
                    required = false
            ) String key,
            @Valid @RequestBody CreatePaymentRequest request) {

        validateInternalKey(key);

        return paymentService.createPayment(request);
    }

    // Customer reads their own payment.
    @GetMapping("/api/v1/payments/orders/{orderId}")
    public PaymentResponse getMyPayment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long orderId) {

        return paymentService.getMyPayment(
                orderId,
                jwt.getSubject()
        );
    }

    // Simulates a provider callback. Internal only.
    @PostMapping("/internal/v1/payments/{paymentId}/mock-result")
    public PaymentResponse mockProviderResult(
            @RequestHeader("X-Internal-Service-Key") String key,
            @PathVariable Long paymentId,
            @Valid @RequestBody MockPaymentResultRequest request) {

        validateInternalKey(key);

        return paymentService.processProviderResult(
                paymentId,
                request
        );
    }
}