package com.mousamart.reviewservice.controller;

import com.mousamart.reviewservice.dto.ReviewDtos.*;

import com.mousamart.reviewservice.dto.PageResponse;

import com.mousamart.reviewservice.service.ReviewService;

import jakarta.validation.Valid;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.validation.annotation.Validated;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/reviews")
@Validated
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    // Create review.
    @PostMapping
    public ResponseEntity<ReviewResponse> createReview(

            @AuthenticationPrincipal Jwt jwt,

            @Valid @RequestBody CreateReviewRequest request

    ) {

        ReviewResponse response =
                reviewService.createReview(
                        jwt.getSubject(),
                        jwt.getTokenValue(),
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Get approved product reviews.
    @GetMapping("/products/{productId}")
    public ResponseEntity<PageResponse<ReviewResponse>> getProductReviews(

            @PathVariable Long productId,

            @RequestParam(defaultValue = "0")
            @Min(0) int page,

            @RequestParam(defaultValue = "20")
            @Min(1) @Max(100) int size

    ) {

        return ResponseEntity.ok(
                reviewService.getProductReviews(
                        productId,
                        page,
                        size
                )
        );
    }

    // Get product rating summary.
    @GetMapping("/products/{productId}/summary")
    public ResponseEntity<ReviewSummary> getProductSummary(
            @PathVariable Long productId
    ) {

        return ResponseEntity.ok(
                reviewService.getProductSummary(productId)
        );
    }

    // Get current user's reviews.
    @GetMapping("/me")
    public ResponseEntity<PageResponse<ReviewResponse>> getMyReviews(

            @AuthenticationPrincipal Jwt jwt,

            @RequestParam(defaultValue = "0")
            @Min(0) int page,

            @RequestParam(defaultValue = "20")
            @Min(1) @Max(100) int size

    ) {

        return ResponseEntity.ok(
                reviewService.getMyReviews(
                        jwt.getSubject(),
                        page,
                        size
                )
        );
    }

    // Admin: get pending reviews.
    @GetMapping("/admin/pending")
    public ResponseEntity<PageResponse<ReviewResponse>> getPendingReviews(

            @RequestParam(defaultValue = "0")
            @Min(0) int page,

            @RequestParam(defaultValue = "20")
            @Min(1) @Max(100) int size

    ) {

        return ResponseEntity.ok(
                reviewService.getPendingReviews(page, size)
        );
    }

    // Admin: approve or reject review.
    @PatchMapping("/{reviewId}/moderation")
    public ResponseEntity<ReviewResponse> moderateReview(

            @PathVariable Long reviewId,

            @Valid @RequestBody ModerationRequest request

    ) {

        return ResponseEntity.ok(
                reviewService.moderateReview(
                        reviewId,
                        request.status()
                )
        );
    }
}