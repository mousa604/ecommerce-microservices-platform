package com.mousamart.notificationservice.repository;

import com.mousamart.notificationservice.entity.NotificationDelivery;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationDeliveryRepository
        extends JpaRepository<NotificationDelivery, Long> {
}