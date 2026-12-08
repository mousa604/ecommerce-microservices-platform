package com.mousamart.inventoryservice.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "stock_reservations")
public class StockReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_key",
            nullable = false,
            unique = true,
            length = 100)
    private String reservationKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @OneToMany(
            mappedBy = "reservation",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<StockReservationItem> items = new ArrayList<>();

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected StockReservation() {
    }

    public StockReservation(String reservationKey) {
        this.reservationKey = reservationKey;
        this.status = ReservationStatus.ACTIVE;
    }

    public void addItem(StockReservationItem item) {
        item.setReservation(this);
        items.add(item);
    }

    public void changeStatus(ReservationStatus status) {
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getReservationKey() {
        return reservationKey;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public List<StockReservationItem> getItems() {
        return items;
    }
}