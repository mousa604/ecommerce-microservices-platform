package com.mousamart.paymentservice.repository;

import com.mousamart.paymentservice.entity.Payment;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(Long orderId);

    @EntityGraph(attributePaths = "attempts")
    Optional<Payment> findByOrderIdAndAccountId(
            Long orderId,
            String accountId
    );

    @EntityGraph(attributePaths = "attempts")
    Optional<Payment> findByIdAndAccountId(
            Long id,
            String accountId
    );
}