
package com.mousamart.inventoryservice.repository;

import com.mousamart.inventoryservice.entity.StockReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StockReservationRepository
        extends JpaRepository<StockReservation, Long> {

    // Ensure that a reservation record exists.
    // If the key already exists, do nothing.
    @Modifying
    @Query(value = """
            INSERT IGNORE INTO stock_reservations
                (reservation_key, status, created_at, updated_at)
            VALUES
                (:reservationKey, :status, NOW(), NOW())
            """, nativeQuery = true)
    int ensureReservationExists(
            @Param("reservationKey") String reservationKey,
            @Param("status") String status
    );

    // Lock the reservation row until the current transaction finishes.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StockReservation> findByReservationKey(
            String reservationKey
    );

}
