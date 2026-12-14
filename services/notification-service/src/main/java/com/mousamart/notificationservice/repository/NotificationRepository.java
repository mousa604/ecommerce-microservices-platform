package com.mousamart.notificationservice.repository;

import com.mousamart.notificationservice.entity.Notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    boolean existsByEventId(String eventId);

    Page<Notification> findByAccountIdOrderByCreatedAtDesc(
            String accountId,
            Pageable pageable
    );

    long countByAccountIdAndReadFalse(String accountId);
}