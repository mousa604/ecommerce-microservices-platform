
package com.mousamart.orderservice.service;

import com.mousamart.orderservice.entity.Order;
import com.mousamart.orderservice.entity.SagaStatus;
import com.mousamart.orderservice.repository.OrderRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CompensationReconciliationService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    CompensationReconciliationService.class
            );

    private final OrderRepository orderRepository;
    private final CompensationProcessor compensationProcessor;

    public CompensationReconciliationService(
            OrderRepository orderRepository,
            CompensationProcessor compensationProcessor
    ) {
        this.orderRepository = orderRepository;
        this.compensationProcessor = compensationProcessor;
    }

    @Scheduled(
            fixedDelayString =
                    "${app.saga.compensation-reconciliation-delay:30000}"
    )
    public void reconcilePendingCompensations() {

        log.info("Starting compensation reconciliation");

        List<Order> pendingOrders =
                orderRepository.findAllBySagaStatus(
                        SagaStatus.COMPENSATION_PENDING,
                        PageRequest.of(
                                0,
                                50,
                                Sort.by(Sort.Direction.ASC, "createdAt")
                        )
                );

        if (pendingOrders.isEmpty()) {
            log.info("No pending compensations found");
            return;
        }

        log.info(
                "Found {} pending compensations",
                pendingOrders.size()
        );

        for (Order order : pendingOrders) {

            try {
                compensationProcessor.reconcileOrder(order.getId());

                log.info(
                        "Compensation reconciliation completed for order: {}",
                        order.getOrderNumber()
                );

            } catch (Exception exception) {

                log.error(
                        "Compensation reconciliation failed for order: {}. It will be retried later.",
                        order.getOrderNumber(),
                        exception
                );
            }
        }

        log.info("Compensation reconciliation finished");
    }
}
