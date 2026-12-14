package com.mousamart.orderservice.messaging;

import com.google.gson.Gson;

import com.mousamart.orderservice.config.RabbitMQConfig;
import com.mousamart.orderservice.entity.Order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Component
public class NotificationEventPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(NotificationEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final Gson gson = new Gson();

    public NotificationEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void orderConfirmed(Order order) {
        publish("ORDER_CONFIRMED", "notification.order.confirmed", order, null);
    }

    public void paymentFailed(Order order, String reason) {
        publish("PAYMENT_FAILED", "notification.payment.failed", order, reason);
    }

    // Same field names as notification-service's NotificationEvent record.
    private record Event(
            String eventId,
            String eventType,
            String occurredAt,
            String accountId,
            String recipientEmail,
            Long orderId,
            String orderNumber,
            BigDecimal amount,
            String currency,
            String reason
    ) {
    }

    private void publish(String eventType, String routingKey,
                         Order order, String reason) {

        // Send only AFTER the DB transaction commits.
        String payload = gson.toJson(new Event(
                UUID.randomUUID().toString(),
                eventType,
                Instant.now().toString(),
                order.getAccountId(),
                null,
                order.getId(),
                order.getOrderNumber(),
                order.getTotalAmount(),
                order.getCurrency(),
                reason
        ));

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            send(routingKey, payload, eventType, order.getId());
                        }
                    });
        } else {
            send(routingKey, payload, eventType, order.getId());
        }
    }

    private void send(String routingKey, String payload,
                      String eventType, Long orderId) {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EVENTS_EXCHANGE, routingKey, payload);
            log.info("Published {} for order {}", eventType, orderId);

        } catch (Exception exception) {
            // A broker problem must not break the order flow.
            log.error("Failed to publish {} for order {}",
                    eventType, orderId, exception);
        }
    }
}