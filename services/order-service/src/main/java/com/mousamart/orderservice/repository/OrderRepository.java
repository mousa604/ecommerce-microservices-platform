package com.mousamart.orderservice.repository;

import com.mousamart.orderservice.entity.Order;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByIdempotencyKey(String idempotencyKey);

    @EntityGraph(attributePaths = {
            "sellerOrders",
    })
    Optional<Order> findByIdAndAccountId(Long id, String accountId);

    @EntityGraph(attributePaths = {
            "sellerOrders",
    })
    Optional<Order> findByOrderNumberAndAccountId(
            String orderNumber,
            String accountId
    );

    @EntityGraph(attributePaths = {
            "sellerOrders"
    })
    List<Order> findAllByAccountIdOrderByCreatedAtDesc(String accountId);
}