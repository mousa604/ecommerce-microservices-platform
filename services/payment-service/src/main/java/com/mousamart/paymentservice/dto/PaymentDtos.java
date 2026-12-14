package com.mousamart.paymentservice.dto;

import com.mousamart.paymentservice.entity.PaymentStatus;
import com.mousamart.paymentservice.entity.PaymentAttemptStatus;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    // Called by Order Service
    public record CreatePaymentRequest(

            @NotNull
            @Positive
            Long orderId,

            @NotBlank
            String accountId,

            @NotNull
            @DecimalMin("0.01")
            BigDecimal amount,

            @NotBlank
            @Size(min = 3, max = 3)
            String currency

    ) {
    }

    // Simulated provider result
    public record MockPaymentResultRequest(

            @NotNull
            PaymentResult status,

            String providerReference,

            String failureReason

    ) {
    }

    public enum PaymentResult {
        SUCCESS,
        FAILED,
        UNKNOWN
    }

    public record OrderPaymentResultRequest(

            @NotNull
            PaymentResult status,

            String paymentReference,

            String reason

    ) {
    }

    public record PaymentAttemptResponse(
            Long id,
            Integer attemptNumber,
            String provider,
            String providerReference,
            BigDecimal amount,
            String currency,
            PaymentAttemptStatus status,
            String failureReason,
            LocalDateTime createdAt
    ) {
    }

    public record PaymentResponse(
            Long id,
            Long orderId,
            BigDecimal amount,
            String currency,
            PaymentStatus status,
            String provider,
            List<PaymentAttemptResponse> attempts,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public record MessageResponse(String message) {
    }
}