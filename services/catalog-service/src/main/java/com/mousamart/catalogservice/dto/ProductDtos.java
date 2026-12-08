package com.mousamart.catalogservice.dto;

import com.mousamart.catalogservice.entity.ProductStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public final class ProductDtos {

    private ProductDtos() {
    }

    public record ImageRequest(

            @NotBlank
            @Size(max = 1000)
            String imageUrl,

            Boolean primary,

            @Min(0)
            Integer displayOrder

    ) {
    }

    public record CreateRequest(

            @NotNull
            @Positive
            Long sellerId,

            @NotNull
            Long categoryId,

            @NotBlank
            @Size(max = 200)
            String name,

            @NotBlank
            @Size(max = 100)
            String sku,

            String description,

            @NotNull
            @DecimalMin("0.00")
            @Digits(integer = 17, fraction = 2)
            BigDecimal price,

            @NotBlank
            @Pattern(regexp = "^[A-Z]{3}$")
            String currency,

            @Valid
            List<ImageRequest> images

    ) {
    }

    public record UpdateRequest(

            @NotNull
            Long categoryId,

            @NotBlank
            @Size(max = 200)
            String name,

            String description,

            @NotNull
            @DecimalMin("0.00")
            @Digits(integer = 17, fraction = 2)
            BigDecimal price,

            @NotBlank
            @Pattern(regexp = "^[A-Z]{3}$")
            String currency,

            @Valid
            List<ImageRequest> images

    ) {
    }

    public record StatusRequest(
            @NotNull ProductStatus status
    ) {
    }

    public record ImageResponse(
            Long id,
            String imageUrl,
            Boolean primary,
            Integer displayOrder
    ) {
    }

    public record Response(
            Long id,
            Long sellerId,
            Long categoryId,
            String categoryName,
            String name,
            String slug,
            String sku,
            String description,
            BigDecimal price,
            String currency,
            ProductStatus status,
            List<ImageResponse> images
    ) {
    }
}