package com.mousamart.paymentservice.repository;

import com.mousamart.paymentservice.entity.PaymentAttempt;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentAttemptRepository
        extends JpaRepository<PaymentAttempt, Long> {

    Optional<PaymentAttempt> findByIdempotencyKey(String idempotencyKey);

    Optional<PaymentAttempt> findByPaymentIdAndAttemptNumber(
            Long paymentId,
            Integer attemptNumber
    );
}