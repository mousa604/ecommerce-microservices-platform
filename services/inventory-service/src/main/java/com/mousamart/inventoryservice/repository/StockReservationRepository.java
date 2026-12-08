package com.mousamart.inventoryservice.repository;

import com.mousamart.inventoryservice.entity.StockReservation;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StockReservationRepository
        extends JpaRepository<StockReservation, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<StockReservation> findByReservationKey(
            String reservationKey
    );
}