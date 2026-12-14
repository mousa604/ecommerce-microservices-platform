package com.mousamart.notificationservice.controller;

import com.mousamart.notificationservice.dto.NotificationDtos.*;
import com.mousamart.notificationservice.dto.PageResponse;

import com.mousamart.notificationservice.service.NotificationService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.validation.annotation.Validated;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
@Validated
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(
            NotificationService notificationService
    ) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<NotificationResponse>> getMyNotifications(
            @AuthenticationPrincipal Jwt jwt,

            @RequestParam(defaultValue = "0")
            @Min(0) int page,

            @RequestParam(defaultValue = "20")
            @Min(1) @Max(100) int size
    ) {

        return ResponseEntity.ok(
                notificationService.getMyNotifications(
                        jwt.getSubject(),
                        page,
                        size
                )
        );
    }

    @GetMapping("/unread-count")
    public ResponseEntity<UnreadCountResponse> getUnreadCount(
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(
                notificationService.getUnreadCount(
                        jwt.getSubject()
                )
        );
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<MessageResponse> markAsRead(
            @PathVariable Long notificationId,
            @AuthenticationPrincipal Jwt jwt
    ) {

        notificationService.markAsRead(
                notificationId,
                jwt.getSubject()
        );

        return ResponseEntity.ok(
                new MessageResponse("Notification marked as read")
        );
    }

    @PatchMapping("/read-all")
    public ResponseEntity<MessageResponse> markAllAsRead(
            @AuthenticationPrincipal Jwt jwt
    ) {

        notificationService.markAllAsRead(jwt.getSubject());

        return ResponseEntity.ok(
                new MessageResponse("All notifications marked as read")
        );
    }
}