package com.mousamart.orderservice.entity;

import jakarta.persistence.*;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private String accountId;

    @Column(name = "order_number", nullable = false, unique = true)
    private String orderNumber;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "shipping_fee", nullable = false, precision = 19, scale = 2)
    private BigDecimal shippingFee;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal discount;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "shipping_address_snapshot", columnDefinition = "json")
    private Map<String, Object> shippingAddressSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "saga_status", nullable = false)
    private SagaStatus sagaStatus;

    @Column(name = "current_step")
    private String currentStep;

    @Column(name = "reservation_key")
    private String reservationKey;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @OneToMany(
            mappedBy = "order",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<SellerOrder> sellerOrders = new ArrayList<>();

    @OneToMany(
            mappedBy = "order",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<OrderStatusHistory> statusHistory = new ArrayList<>();

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Order() {
    }

    public Order(
            String accountId,
            String orderNumber,
            String idempotencyKey,
            BigDecimal subtotal,
            BigDecimal shippingFee,
            BigDecimal discount,
            BigDecimal totalAmount,
            String currency,
            Map<String, Object> shippingAddressSnapshot) {

        this.accountId = accountId;
        this.orderNumber = orderNumber;
        this.idempotencyKey = idempotencyKey;
        this.subtotal = subtotal;
        this.shippingFee = shippingFee;
        this.discount = discount;
        this.totalAmount = totalAmount;
        this.currency = currency;
        this.shippingAddressSnapshot = shippingAddressSnapshot;

        this.status = OrderStatus.PENDING;
        this.sagaStatus = SagaStatus.STARTED;
        this.currentStep = "ORDER_CREATED";
    }

    public void addSellerOrder(SellerOrder sellerOrder) {
        sellerOrders.add(sellerOrder);
        sellerOrder.setOrder(this);
    }

    public void addHistory(
            OrderStatus oldStatus,
            OrderStatus newStatus,
            String reason) {

        statusHistory.add(
                new OrderStatusHistory(oldStatus, newStatus, reason, this)
        );
    }

    public void updateStatus(
            OrderStatus newStatus,
            SagaStatus newSagaStatus,
            String step,
            String reason) {

        OrderStatus oldStatus = this.status;

        this.status = newStatus;
        this.sagaStatus = newSagaStatus;
        this.currentStep = step;
        this.failureReason = reason;

        addHistory(oldStatus, newStatus, reason);
    }

    public void setReservationKey(String reservationKey) {
        this.reservationKey = reservationKey;
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getShippingFee() {
        return shippingFee;
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Map<String, Object> getShippingAddressSnapshot() {
        return shippingAddressSnapshot;
    }

    public SagaStatus getSagaStatus() {
        return sagaStatus;
    }

    public String getCurrentStep() {
        return currentStep;
    }

    public String getReservationKey() {
        return reservationKey;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public List<SellerOrder> getSellerOrders() {
        return sellerOrders;
    }

    public List<OrderStatusHistory> getStatusHistory() {
        return statusHistory;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}