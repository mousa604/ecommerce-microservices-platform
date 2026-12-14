
package com.mousamart.orderservice.repository;

import com.mousamart.orderservice.entity.Order;
import com.mousamart.orderservice.entity.SagaStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    List<Order> findAllBySagaStatus(
            SagaStatus sagaStatus,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT o
        FROM Order o
        WHERE o.id = :id
          AND o.sagaStatus = :sagaStatus
        """)
    Optional<Order> findByIdAndSagaStatusForUpdate(
            @Param("id") Long id,
            @Param("sagaStatus") SagaStatus sagaStatus
    );
}
