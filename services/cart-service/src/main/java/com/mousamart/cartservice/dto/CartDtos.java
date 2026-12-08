package com.mousamart.cartservice.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.util.List;

public final class CartDtos {

    private CartDtos() {
    }

    public record AddCartItemRequest(

            @NotNull
            @Positive
            Long productId,

            @NotNull
            @Min(1)
            @Max(999)
            Integer quantity

    ) {
    }

    public record UpdateCartItemRequest(

            @NotNull
            @Min(1)
            @Max(999)
            Integer quantity

    ) {
    }

    public record CartItemResponse(

            Long productId,

            Integer quantity

    ) {
    }

    public record CartResponse(

            Long cartId,

            String accountId,

            List<CartItemResponse> items,

            Integer totalItems,

            LocalDateTime createdAt,

            LocalDateTime updatedAt

    ) {
    }

    public record MessageResponse(

            String message

    ) {
    }
}