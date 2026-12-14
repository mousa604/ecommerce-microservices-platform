package com.mousamart.notificationservice.dto;

import java.time.LocalDateTime;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationResponse(
            Long id,
            String eventType,
            String title,
            String message,
            Long referenceId,
            boolean read,
            LocalDateTime createdAt,
            LocalDateTime readAt
    ) {
    }

    public record UnreadCountResponse(
            long unreadCount
    ) {
    }

    public record MessageResponse(
            String message
    ) {
    }
}