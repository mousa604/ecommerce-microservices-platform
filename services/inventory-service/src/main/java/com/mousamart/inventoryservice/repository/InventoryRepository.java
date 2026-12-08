package com.mousamart.inventoryservice.repository;

import com.mousamart.inventoryservice.entity.Inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface InventoryRepository
        extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByProductId(Long productId);

    boolean existsByProductId(Long productId);

    @Modifying(
            flushAutomatically = true,
            clearAutomatically = true
    )
    @Query("""
        UPDATE Inventory i
        SET i.availableQuantity = i.availableQuantity - :quantity,
            i.reservedQuantity = i.reservedQuantity + :quantity
        WHERE i.productId = :productId
          AND i.availableQuantity >= :quantity
        """)
    int reserveStock(
            @Param("productId") Long productId,
            @Param("quantity") Integer quantity
    );

    @Modifying(
            flushAutomatically = true,
            clearAutomatically = true
    )
    @Query("""
        UPDATE Inventory i
        SET i.availableQuantity = i.availableQuantity + :quantity,
            i.reservedQuantity = i.reservedQuantity - :quantity
        WHERE i.productId = :productId
          AND i.reservedQuantity >= :quantity
        """)
    int releaseStock(
            @Param("productId") Long productId,
            @Param("quantity") Integer quantity
    );

    @Modifying(
            flushAutomatically = true,
            clearAutomatically = true
    )
    @Query("""
        UPDATE Inventory i
        SET i.reservedQuantity = i.reservedQuantity - :quantity
        WHERE i.productId = :productId
          AND i.reservedQuantity >= :quantity
        """)
    int commitStock(
            @Param("productId") Long productId,
            @Param("quantity") Integer quantity
    );

    @Modifying(
            flushAutomatically = true,
            clearAutomatically = true
    )
    @Query("""
        UPDATE Inventory i
        SET i.availableQuantity = i.availableQuantity + :delta
        WHERE i.productId = :productId
          AND i.availableQuantity + :delta >= 0
        """)
    int adjustAvailableStock(
            @Param("productId") Long productId,
            @Param("delta") Integer delta
    );
}