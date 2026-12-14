package com.mousamart.notificationservice.service;

import com.mousamart.notificationservice.dto.NotificationEvent;
import com.mousamart.notificationservice.dto.NotificationDtos.*;
import com.mousamart.notificationservice.dto.PageResponse;

import com.mousamart.notificationservice.entity.*;

import com.mousamart.notificationservice.provider.EmailProvider;

import com.mousamart.notificationservice.repository.*;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import org.springframework.http.HttpStatus;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    private final NotificationDeliveryRepository deliveryRepository;

    private final ProcessedEventRepository processedEventRepository;

    private final EmailProvider emailProvider;

    public NotificationService(
            NotificationRepository notificationRepository,
            NotificationDeliveryRepository deliveryRepository,
            ProcessedEventRepository processedEventRepository,
            EmailProvider emailProvider
    ) {
        this.notificationRepository = notificationRepository;
        this.deliveryRepository = deliveryRepository;
        this.processedEventRepository = processedEventRepository;
        this.emailProvider = emailProvider;
    }

    @Transactional
    public void processEvent(NotificationEvent event) {

        validateEvent(event);

        if (processedEventRepository.existsById(event.eventId())) {

            return;
        }

        if (notificationRepository.existsByEventId(event.eventId())) {

            return;
        }

        NotificationContent content = buildContent(event);

        Notification notification = new Notification(
                event.eventId(),
                event.accountId(),
                event.eventType(),
                content.title(),
                content.message(),
                event.orderId()
        );

        notificationRepository.save(notification);

        // Every event creates an in-app notification.
        NotificationDelivery inAppDelivery =
                new NotificationDelivery(
                        notification,
                        NotificationChannel.IN_APP,
                        event.accountId()
                );

        inAppDelivery.markAsSent();

        deliveryRepository.save(inAppDelivery);

        // Email is optional.
        if (event.recipientEmail() != null
                && !event.recipientEmail().isBlank()) {

            sendEmail(notification, event.recipientEmail(), content);
        }

        processedEventRepository.save(
                new ProcessedEvent(
                        event.eventId(),
                        event.eventType()
                )
        );
    }

    private void sendEmail(
            Notification notification,
            String recipient,
            NotificationContent content
    ) {

        NotificationDelivery delivery =
                new NotificationDelivery(
                        notification,
                        NotificationChannel.EMAIL,
                        recipient
                );

        try {

            emailProvider.send(
                    recipient,
                    content.title(),
                    content.message()
            );

            delivery.markAsSent();

        } catch (Exception exception) {

            delivery.markAsFailed(
                    truncate(exception.getMessage(), 500)
            );

            // Email failure must not fail the business event.
        }

        deliveryRepository.save(delivery);
    }

    private void validateEvent(NotificationEvent event) {

        if (event == null
                || event.eventId() == null
                || event.eventId().isBlank()
                || event.eventType() == null
                || event.accountId() == null
                || event.accountId().isBlank()) {

            throw new IllegalArgumentException(
                    "Invalid notification event"
            );
        }

        if (!event.eventType().equals("ORDER_CONFIRMED")
                && !event.eventType().equals("PAYMENT_FAILED")
                && !event.eventType().equals("ORDER_SHIPPED")
                && !event.eventType().equals("ORDER_DELIVERED")) {

            throw new IllegalArgumentException(
                    "Unsupported event type: " + event.eventType()
            );
        }
    }

    private NotificationContent buildContent(NotificationEvent event) {

        String orderNumber = event.orderNumber() == null
                ? String.valueOf(event.orderId())
                : event.orderNumber();

        return switch (event.eventType()) {

            case "ORDER_CONFIRMED" -> new NotificationContent(
                    "Order confirmed",
                    "Your order " + orderNumber
                            + " has been confirmed successfully."
            );

            case "PAYMENT_FAILED" -> new NotificationContent(
                    "Payment failed",
                    "Payment for order " + orderNumber
                            + " could not be completed."
            );

            case "ORDER_SHIPPED" -> new NotificationContent(
                    "Order shipped",
                    "Your order " + orderNumber
                            + " has been shipped."
            );

            case "ORDER_DELIVERED" -> new NotificationContent(
                    "Order delivered",
                    "Your order " + orderNumber
                            + " has been delivered successfully."
            );

            default -> throw new IllegalArgumentException(
                    "Unsupported event type"
            );
        };
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getMyNotifications(
            String accountId,
            int page,
            int size
    ) {

        validatePagination(page, size);

        Pageable pageable = PageRequest.of(page, size);

        Page<NotificationResponse> result =
                notificationRepository
                        .findByAccountIdOrderByCreatedAtDesc(
                                accountId,
                                pageable
                        )
                        .map(this::toResponse);

        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount(String accountId) {

        return new UnreadCountResponse(
                notificationRepository.countByAccountIdAndReadFalse(
                        accountId
                )
        );
    }

    @Transactional
    public void markAsRead(Long notificationId, String accountId) {

        Notification notification =
                notificationRepository.findById(notificationId)
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Notification not found"
                                )
                        );

        if (!notification.getAccountId().equals(accountId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Notification not found"
            );
        }

        notification.markAsRead();
    }

    @Transactional
    public void markAllAsRead(String accountId) {

        Page<Notification> notifications =
                notificationRepository
                        .findByAccountIdOrderByCreatedAtDesc(
                                accountId,
                                Pageable.unpaged()
                        );

        notifications.forEach(Notification::markAsRead);
    }

    private NotificationResponse toResponse(
            Notification notification
    ) {

        return new NotificationResponse(
                notification.getId(),
                notification.getEventType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getReferenceId(),
                notification.isRead(),
                notification.getCreatedAt(),
                notification.getReadAt()
        );
    }

    private void validatePagination(int page, int size) {

        if (page < 0 || size < 1 || size > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid pagination parameters"
            );
        }
    }

    private String truncate(String value, int maxLength) {

        if (value == null) {
            return "Unknown error";
        }

        return value.length() <= maxLength
                ? value
                : value.substring(0, maxLength);
    }

    private record NotificationContent(
            String title,
            String message
    ) {
    }
}