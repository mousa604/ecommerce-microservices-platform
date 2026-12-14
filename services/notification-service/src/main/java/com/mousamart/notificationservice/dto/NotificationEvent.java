package com.mousamart.notificationservice.dto;

import java.math.BigDecimal;

public record NotificationEvent(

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