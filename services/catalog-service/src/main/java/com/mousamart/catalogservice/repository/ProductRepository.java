package com.mousamart.catalogservice.repository;

import com.mousamart.catalogservice.entity.Product;
import com.mousamart.catalogservice.entity.ProductStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProductRepository
        extends JpaRepository<Product, Long> {

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);

    boolean existsBySellerIdAndSku(Long sellerId, String sku);

    Optional<Product> findByIdAndStatus(
            Long id,
            ProductStatus status
    );

    @Query("""
        SELECT p
        FROM Product p
        JOIN p.category c
        WHERE p.status = :status
          AND c.active = true
          AND (
              :keyword IS NULL
              OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(p.description) LIKE LOWER(CONCAT('%', :keyword, '%'))
          )
          AND (:categoryId IS NULL OR c.id = :categoryId)
          AND (:minPrice IS NULL OR p.price >= :minPrice)
          AND (:maxPrice IS NULL OR p.price <= :maxPrice)
        """)
    Page<Product> searchPublishedProducts(
            @Param("keyword") String keyword,
            @Param("categoryId") Long categoryId,
            @Param("minPrice") java.math.BigDecimal minPrice,
            @Param("maxPrice") java.math.BigDecimal maxPrice,
            @Param("status") ProductStatus status,
            Pageable pageable
    );
    Optional<Product> findByIdAndSellerId(
            Long id,
            Long sellerId
    );
}