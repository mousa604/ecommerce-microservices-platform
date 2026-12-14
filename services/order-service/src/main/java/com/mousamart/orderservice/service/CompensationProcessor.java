
package com.mousamart.orderservice.service;

import com.mousamart.orderservice.client.InventoryClient;
import com.mousamart.orderservice.entity.Order;
import com.mousamart.orderservice.entity.OrderStatus;
import com.mousamart.orderservice.entity.SagaStatus;
import com.mousamart.orderservice.repository.OrderRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompensationProcessor {

    private final OrderRepository orderRepository;
    private final InventoryClient inventoryClient;

    public CompensationProcessor(
            OrderRepository orderRepository,
            InventoryClient inventoryClient
    ) {
        this.orderRepository = orderRepository;
        this.inventoryClient = inventoryClient;
    }

    @Transactional
    public void reconcileOrder(Long orderId) {

        // 1. Lock the order and verify its current Saga status.
        Order order = orderRepository
                .findByIdAndSagaStatusForUpdate(
                        orderId,
                        SagaStatus.COMPENSATION_PENDING
                )
                .orElse(null);

        // Another process may have already handled this order.
        if (order == null) {
            return;
        }

        // 2. Get the reservation key.
        String reservationKey = order.getReservationKey();

        if (reservationKey == null || reservationKey.isBlank()) {
            throw new IllegalStateException(
                    "Reservation key is missing for order: "
                            + order.getOrderNumber()
            );
        }

        // 3. Retry the compensation operation.
        inventoryClient.release(reservationKey);

        // 4. Mark compensation as completed.
        order.updateStatus(
                OrderStatus.CANCELLED,
                SagaStatus.FAILED,
                "INVENTORY_COMPENSATED",
                "Inventory reservation released successfully during reconciliation"
        );

        orderRepository.saveAndFlush(order);
    }
}
