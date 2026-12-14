package com.mousamart.reviewservice.dto;

import com.mousamart.reviewservice.entity.ReviewStatus;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class ReviewDtos {

    private ReviewDtos() {
    }

    public record CreateReviewRequest(

            @NotNull
            Long orderId,

            @NotNull
            Long orderItemId,

            @NotNull
            @Min(1)
            @Max(5)
            Integer rating,

            @Size(max = 2000)
            String comment

    ) {
    }

    public record ModerationRequest(

            @NotNull
            ReviewStatus status

    ) {
    }

    public record ReviewResponse(

            Long id,

            Long productId,

            String productName,

            Integer rating,

            String comment,

            ReviewStatus status,

            LocalDateTime createdAt

    ) {
    }

    public record ReviewSummary(

            long reviewCount,

            double averageRating

    ) {
    }

    public record MessageResponse(String message) {
    }
}