package com.mousamart.reviewservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderResponse(

        Long id,

        String orderNumber,

        String accountId,

        String status,

        List<SellerOrderResponse> sellerOrders

) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SellerOrderResponse(

            Long sellerId,

            String status,

            List<OrderItemResponse> items

    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OrderItemResponse(

            Long id,

            Long productId,

            String productName,

            String sku

    ) {
    }
}