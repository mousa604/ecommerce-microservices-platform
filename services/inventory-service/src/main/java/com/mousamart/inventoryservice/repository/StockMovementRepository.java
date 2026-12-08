package com.mousamart.inventoryservice.repository;

import com.mousamart.inventoryservice.entity.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockMovementRepository
        extends JpaRepository<StockMovement, Long> {
}