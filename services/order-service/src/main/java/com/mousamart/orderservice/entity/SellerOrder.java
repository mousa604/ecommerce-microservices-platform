package com.mousamart.orderservice.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.BatchSize;


@Entity
@Table(
        name = "seller_orders",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_order_seller",
                        columnNames = {"order_id", "seller_id"}
                )
        }
)
public class SellerOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(name = "seller_id", nullable = false)
    private Long sellerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(name = "shipping_fee", nullable = false, precision = 19, scale = 2)
    private BigDecimal shippingFee;

    @OneToMany(
            mappedBy = "sellerOrder",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @BatchSize(size = 50)
    private List<OrderItem> items = new ArrayList<>();

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected SellerOrder() {
    }

    public SellerOrder(Long sellerId) {
        this.sellerId = sellerId;
        this.status = OrderStatus.PENDING;
        this.shippingFee = BigDecimal.ZERO;
    }

    public void addItem(OrderItem item) {
        items.add(item);
        item.setSellerOrder(this);
    }

    public void setOrder(Order order) {
        this.order = order;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getSellerId() { return sellerId; }
    public OrderStatus getStatus() { return status; }
    public BigDecimal getShippingFee() { return shippingFee; }
    public List<OrderItem> getItems() { return items; }
}