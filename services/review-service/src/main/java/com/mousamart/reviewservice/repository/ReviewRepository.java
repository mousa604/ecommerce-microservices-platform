package com.mousamart.reviewservice.repository;

import com.mousamart.reviewservice.entity.Review;
import com.mousamart.reviewservice.entity.ReviewStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReviewRepository
        extends JpaRepository<Review, Long> {

    boolean existsByAccountIdAndOrderItemId(
            String accountId,
            Long orderItemId
    );

    Page<Review> findByProductIdAndStatusOrderByCreatedAtDesc(
            Long productId,
            ReviewStatus status,
            Pageable pageable
    );

    Page<Review> findByAccountIdOrderByCreatedAtDesc(
            String accountId,
            Pageable pageable
    );

    Page<Review> findByStatusOrderByCreatedAtAsc(
            ReviewStatus status,
            Pageable pageable
    );

    interface ProductReviewSummaryProjection {

        Long getReviewCount();

        Double getAverageRating();
    }

    @Query("""
        SELECT
            COUNT(r) AS reviewCount,
            COALESCE(AVG(r.rating), 0.0) AS averageRating
        FROM Review r
        WHERE r.productId = :productId
          AND r.status = :status
        """)
    ProductReviewSummaryProjection getProductSummary(
            Long productId,
            ReviewStatus status
    );
}
