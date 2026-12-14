package com.mousamart.orderservice.dto;

import com.mousamart.orderservice.entity.OrderStatus;
import com.mousamart.orderservice.entity.SagaStatus;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record ShippingAddressRequest(

            @NotBlank
            String fullName,

            @NotBlank
            String phone,

            @NotBlank
            String country,

            @NotBlank
            String city,

            @NotBlank
            String street,

            String building,

            String apartment,

            String postalCode

    ) {
        public Map<String, Object> toSnapshot() {
            return Map.ofEntries(
                    Map.entry("fullName", fullName),
                    Map.entry("phone", phone),
                    Map.entry("country", country),
                    Map.entry("city", city),
                    Map.entry("street", street),
                    Map.entry("building", building == null ? "" : building),
                    Map.entry("apartment", apartment == null ? "" : apartment),
                    Map.entry("postalCode", postalCode == null ? "" : postalCode)
            );
        }
    }

    public record CheckoutRequest(

            @NotNull
            @Valid
            ShippingAddressRequest shippingAddress

    ) {
    }

    public record CartItemData(
            Long productId,
            Integer quantity
    ) {
    }

    public record CartResponse(
            Long cartId,
            String accountId,
            List<CartItemData> items,
            Integer totalItems
    ) {
    }

    public record ProductResponse(
            Long id,
            Long sellerId,
            String name,
            String sku,
            BigDecimal price,
            String currency,
            String status
    ) {
    }

    public record InventoryItemRequest(
            Long productId,
            Integer quantity
    ) {
    }

    public record InventoryReserveRequest(
            String reservationKey,
            List<InventoryItemRequest> items
    ) {
    }

    public record InventoryReservationResponse(
            Long id,
            String reservationKey,
            String status
    ) {
    }

    public record PaymentResultRequest(

            @NotNull
            PaymentResult status,

            String paymentReference,

            String reason

    ) {
    }

    public enum PaymentResult {
        SUCCESS,
        FAILED,
        UNKNOWN
    }

    public record OrderItemResponse(
            Long id,
            Long productId,
            String productName,
            String sku,
            BigDecimal unitPrice,
            Integer quantity,
            BigDecimal lineTotal
    ) {
    }

    public record SellerOrderResponse(
            Long sellerId,
            OrderStatus status,
            List<OrderItemResponse> items
    ) {
    }

    public record OrderResponse(
            Long id,
            String orderNumber,
            String accountId,
            BigDecimal subtotal,
            BigDecimal shippingFee,
            BigDecimal discount,
            BigDecimal totalAmount,
            String currency,
            OrderStatus status,
            SagaStatus sagaStatus,
            Map<String, Object> shippingAddress,
            List<SellerOrderResponse> sellerOrders,
            String failureReason,
            LocalDateTime createdAt
    ) {
    }

    public record MessageResponse(String message) {
    }
}