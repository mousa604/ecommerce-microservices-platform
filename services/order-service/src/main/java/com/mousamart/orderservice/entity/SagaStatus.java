package com.mousamart.orderservice.entity;

public enum SagaStatus {

    STARTED,
    INVENTORY_RESERVED,
    PAYMENT_PENDING,
    COMPLETED,
    FAILED,
    COMPENSATION_PENDING
}