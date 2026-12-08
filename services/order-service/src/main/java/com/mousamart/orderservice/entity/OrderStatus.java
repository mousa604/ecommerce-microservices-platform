package com.mousamart.orderservice.entity;

public enum OrderStatus {

    PENDING,
    PENDING_PAYMENT,
    CONFIRMED,
    PAYMENT_FAILED,
    CANCELLED,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    REFUND_PENDING,
    REFUNDED
}