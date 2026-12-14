package com.mousamart.notificationservice.repository;

import com.mousamart.notificationservice.entity.ProcessedEvent;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository
        extends JpaRepository<ProcessedEvent, String> {
}