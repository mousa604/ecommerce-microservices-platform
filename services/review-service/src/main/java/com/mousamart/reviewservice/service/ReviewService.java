package com.mousamart.reviewservice.service;

import com.mousamart.reviewservice.client.OrderClient;

import com.mousamart.reviewservice.dto.OrderResponse;

import com.mousamart.reviewservice.dto.ReviewDtos.*;

import com.mousamart.reviewservice.dto.PageResponse;

import com.mousamart.reviewservice.entity.Review;
import com.mousamart.reviewservice.entity.ReviewStatus;

import com.mousamart.reviewservice.repository.ReviewRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import org.springframework.http.HttpStatus;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import org.springframework.web.server.ResponseStatusException;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;

    private final OrderClient orderClient;

    public ReviewService(
            ReviewRepository reviewRepository,
            OrderClient orderClient
    ) {

        this.reviewRepository = reviewRepository;
        this.orderClient = orderClient;
    }

    // Create a review after verifying the purchased item.
    @Transactional
    public ReviewResponse createReview(
            String accountId,
            String accessToken,
            CreateReviewRequest request
    ) {

        // 1. Get the order from Order Service.
        OrderResponse order = orderClient.getOrder(
                request.orderId(),
                accessToken
        );

        // 2. Verify that the order belongs to this account.
        if (order == null ||
                !accountId.equals(order.accountId())) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Order not found"
            );
        }

        // 3. Find the purchased item and its seller order.
        OrderResponse.SellerOrderResponse matchedSellerOrder = null;

        OrderResponse.OrderItemResponse matchedItem = null;

        if (order.sellerOrders() != null) {

            for (OrderResponse.SellerOrderResponse sellerOrder :
                    order.sellerOrders()) {

                if (sellerOrder.items() == null) {
                    continue;
                }

                for (OrderResponse.OrderItemResponse item :
                        sellerOrder.items()) {


                    if (item.id() != null &&
                            item.id().equals(request.orderItemId())) {

                        matchedSellerOrder = sellerOrder;
                        matchedItem = item;


                        break;
                    }
                }

                if (matchedItem != null) {

                    break;
                }
            }
        }


        // 4. Verify that the item belongs to this order.
        if (matchedItem == null) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Order item not found"
            );
        }

        // 5. Verify that this seller has delivered the item.
        if (!"CONFIRMED".equalsIgnoreCase(
                order.status()
        )) {


            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You can review this product only after confirmed"
            );
        }

        // 6. Prevent duplicate reviews.
        if (reviewRepository.existsByAccountIdAndOrderItemId(
                accountId,
                request.orderItemId()
        )) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You have already reviewed this order item"
            );
        }

        // 7. Create the review using trusted order data.
        Review review = new Review(
                accountId,
                order.id(),
                matchedItem.id(),
                matchedItem.productId(),
                matchedItem.productName(),
                matchedItem.sku(),
                request.rating(),
                request.comment()
        );

        Review savedReview = reviewRepository.save(review);

        return toResponse(savedReview);
    }

    // Get approved reviews for a product.
    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> getProductReviews(
            Long productId,
            int page,
            int size
    ) {

        validatePagination(page, size);

        Pageable pageable = PageRequest.of(page, size);

        Page<ReviewResponse> result =
                reviewRepository
                        .findByProductIdAndStatusOrderByCreatedAtDesc(
                                productId,
                                ReviewStatus.APPROVED,
                                pageable
                        )
                        .map(this::toResponse);

        return PageResponse.from(result);
    }

    // Get product rating statistics.
    @Transactional(readOnly = true)
    public ReviewSummary getProductSummary(Long productId) {

        ReviewRepository.ProductReviewSummaryProjection result =
                reviewRepository.getProductSummary(
                        productId,
                        ReviewStatus.APPROVED
                );

        return new ReviewSummary(
                result.getReviewCount() == null
                        ? 0
                        : result.getReviewCount(),

                result.getAverageRating() == null
                        ? 0.0
                        : result.getAverageRating()
        );
    }

    // Get current user's reviews.
    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> getMyReviews(
            String accountId,
            int page,
            int size
    ) {

        validatePagination(page, size);

        Pageable pageable = PageRequest.of(page, size);

        Page<ReviewResponse> result =
                reviewRepository
                        .findByAccountIdOrderByCreatedAtDesc(
                                accountId,
                                pageable
                        )
                        .map(this::toResponse);

        return PageResponse.from(result);
    }

    // Admin: get pending reviews.
    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> getPendingReviews(
            int page,
            int size
    ) {

        validatePagination(page, size);

        Pageable pageable = PageRequest.of(page, size);

        Page<ReviewResponse> result =
                reviewRepository
                        .findByStatusOrderByCreatedAtAsc(
                                ReviewStatus.PENDING,
                                pageable
                        )
                        .map(this::toResponse);

        return PageResponse.from(result);
    }

    // Admin: approve or reject a review.
    @Transactional
    public ReviewResponse moderateReview(
            Long reviewId,
            ReviewStatus newStatus
    ) {

        if (newStatus == null ||
                newStatus == ReviewStatus.PENDING) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Review status must be APPROVED or REJECTED"
            );
        }

        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Review not found"
                        )
                );

        if (review.getStatus() != ReviewStatus.PENDING) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending reviews can be moderated"
            );
        }

        if (newStatus == ReviewStatus.APPROVED) {
            review.approve();
        } else {
            review.reject();
        }

        return toResponse(review);
    }

    private ReviewResponse toResponse(Review review) {

        return new ReviewResponse(
                review.getId(),
                review.getProductId(),
                review.getProductName(),
                review.getRating(),
                review.getComment(),
                review.getStatus(),
                review.getCreatedAt()
        );
    }

    private void validatePagination(int page, int size) {

        if (page < 0 || size < 1 || size > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid pagination parameters"
            );
        }
    }
}