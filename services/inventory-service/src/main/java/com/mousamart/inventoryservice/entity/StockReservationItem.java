package com.mousamart.inventoryservice.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "stock_reservation_items")
public class StockReservationItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id", nullable = false)
    private StockReservation reservation;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false)
    private Integer quantity;

    protected StockReservationItem() {
    }

    public StockReservationItem(Long productId, Integer quantity) {
        this.productId = productId;
        this.quantity = quantity;
    }

    public void setReservation(StockReservation reservation) {
        this.reservation = reservation;
    }

    public Long getProductId() {
        return productId;
    }

    public Integer getQuantity() {
        return quantity;
    }
}