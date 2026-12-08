package com.mousamart.inventoryservice.dto;

import com.mousamart.inventoryservice.entity.ReservationStatus;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

public final class InventoryDtos {

    private InventoryDtos() {
    }

    public record CreateInventoryRequest(

            @NotNull
            @Positive
            Long productId,

            @NotNull
            @PositiveOrZero
            Integer initialQuantity

    ) {
    }

    public record AdjustStockRequest(

            @NotNull
            Integer quantityDelta,

            @NotBlank
            @Size(max = 255)
            String reason

    ) {
    }

    public record ReservationItemRequest(

            @NotNull
            @Positive
            Long productId,

            @NotNull
            @Positive
            Integer quantity

    ) {
    }

    public record ReserveRequest(

            @NotBlank
            @Size(max = 100)
            String reservationKey,

            @NotEmpty
            @Valid
            List<ReservationItemRequest> items

    ) {
    }

    public record InventoryResponse(
            Long productId,
            Integer availableQuantity,
            Integer reservedQuantity,
            Integer totalQuantity
    ) {
    }

    public record ReservationItemResponse(
            Long productId,
            Integer quantity
    ) {
    }

    public record ReservationResponse(
            String reservationKey,
            ReservationStatus status,
            List<ReservationItemResponse> items
    ) {
    }

    public record MessageResponse(String message) {
    }
}