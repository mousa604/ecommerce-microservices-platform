package com.mousamart.inventoryservice.service;

import com.mousamart.inventoryservice.dto.InventoryDtos.*;
import com.mousamart.inventoryservice.entity.*;
import com.mousamart.inventoryservice.repository.*;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final StockReservationRepository reservationRepository;
    private final StockMovementRepository movementRepository;

    public InventoryService(
            InventoryRepository inventoryRepository,
            StockReservationRepository reservationRepository,
            StockMovementRepository movementRepository) {

        this.inventoryRepository = inventoryRepository;
        this.reservationRepository = reservationRepository;
        this.movementRepository = movementRepository;
    }

    // =====================================
    // CREATE INVENTORY
    // =====================================

    @Transactional
    public InventoryResponse createInventory(
            CreateInventoryRequest request) {

        if (inventoryRepository.existsByProductId(request.productId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inventory already exists for this product"
            );
        }

        Inventory inventory = new Inventory(
                request.productId(),
                request.initialQuantity()
        );

        inventoryRepository.save(inventory);

        if (request.initialQuantity() > 0) {
            movementRepository.save(
                    new StockMovement(
                            request.productId(),
                            MovementType.STOCK_IN,
                            request.initialQuantity(),
                            null,
                            "Initial stock"
                    )
            );
        }

        return toInventoryResponse(inventory);
    }

    // =====================================
    // GET INVENTORY
    // =====================================

    @Transactional(readOnly = true)
    public InventoryResponse getInventory(Long productId) {

        Inventory inventory = inventoryRepository
                .findByProductId(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Inventory not found for this product"
                ));

        return toInventoryResponse(inventory);
    }

    // =====================================
    // ADJUST STOCK
    // =====================================

    @Transactional
    public InventoryResponse adjustStock(
            Long productId,
            AdjustStockRequest request) {

        int delta = request.quantityDelta();

        int updatedRows = inventoryRepository.adjustAvailableStock(
                productId,
                delta
        );

        if (updatedRows == 0) {

            if (!inventoryRepository.existsByProductId(productId)) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Inventory not found"
                );
            }

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient available stock for this adjustment"
            );
        }

        MovementType movementType = delta > 0
                ? MovementType.STOCK_IN
                : MovementType.STOCK_OUT;

        movementRepository.save(
                new StockMovement(
                        productId,
                        movementType,
                        Math.abs(delta),
                        null,
                        request.reason()
                )
        );

        return getInventory(productId);
    }

    // =====================================
    // RESERVE STOCK
    // =====================================


    @Transactional
    public ReservationResponse reserveStock(ReserveRequest request) {

        // 1. Normalize reservation items.
        Map<Long, Integer> requestedItems =
                normalizeItems(request.items());

        // 2. Ensure a reservation record exists.
        int inserted = reservationRepository.ensureReservationExists(
                request.reservationKey(),
                ReservationStatus.ACTIVE.name()
        );

        // 3. Lock the reservation record.
        StockReservation reservation =
                reservationRepository.findByReservationKey(
                        request.reservationKey()
                ).orElseThrow();

        // 4. Handle an existing reservation.
        if (inserted == 0) {

            // The reservation was cancelled before it could be created.
            if (reservation.getStatus() == ReservationStatus.CANCELLED) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Reservation was already cancelled"
                );
            }

            // A released reservation cannot be reserved again.
            if (reservation.getStatus() == ReservationStatus.RELEASED) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Reservation was already released"
                );
            }

            // Check that the same key is not reused with different items.
            if (!toQuantityMap(reservation).equals(requestedItems)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Reservation key was already used with different items"
                );
            }

            // Return the existing reservation (ACTIVE or COMMITTED).
            return toReservationResponse(reservation);
        }

        // 5. Add requested items to the newly created reservation.
        requestedItems.forEach((productId, quantity) ->
                reservation.addItem(
                        new StockReservationItem(productId, quantity)
                )
        );

        // 6. Save reservation and its items first.
        reservationRepository.saveAndFlush(reservation);

        // 7. Reserve stock for each product.
        // Process product IDs in a stable order to reduce deadlock risk.
        for (Map.Entry<Long, Integer> item : requestedItems.entrySet()) {

            int updatedRows = inventoryRepository.reserveStock(
                    item.getKey(),
                    item.getValue()
            );

            if (updatedRows == 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Insufficient stock for product: " + item.getKey()
                );
            }

            // 8. Record the stock movement.
            movementRepository.save(
                    new StockMovement(
                            item.getKey(),
                            MovementType.RESERVED,
                            item.getValue(),
                            request.reservationKey(),
                            "Stock reserved"
                    )
            );
        }

        // 9. Return the newly created reservation.
        return new ReservationResponse(
                reservation.getReservationKey(),
                ReservationStatus.ACTIVE,
                requestedItems.entrySet().stream()
                        .map(e -> new ReservationItemResponse(
                                e.getKey(),
                                e.getValue()
                        ))
                        .toList()
        );
    }


    // =====================================
    // RELEASE RESERVATION
    // =====================================


    @Transactional
    public ReservationResponse releaseReservation(String reservationKey) {

        // 1. Ensure a reservation record exists.
        // If no reservation exists, create it with CANCELLED status.
        reservationRepository.ensureReservationExists(
                reservationKey,
                ReservationStatus.CANCELLED.name()
        );

        // 2. Lock the reservation record.
        StockReservation reservation =
                reservationRepository.findByReservationKey(reservationKey)
                        .orElseThrow();

        // 3. If already cancelled, no stock was reserved.
        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            return toReservationResponse(reservation);
        }

        // 4. If already released, do not release stock again.
        if (reservation.getStatus() == ReservationStatus.RELEASED) {
            return toReservationResponse(reservation);
        }

        // 5. A committed reservation cannot be released.
        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only active reservations can be released"
            );
        }

        // 6. Copy items before bulk updates.
        // The UPDATE queries use clearAutomatically = true.
        List<StockReservationItem> items =
                List.copyOf(reservation.getItems());

        // 7. Change status before the first bulk UPDATE.
        reservation.changeStatus(ReservationStatus.RELEASED);

        // 8. Release reserved stock.
        for (StockReservationItem item : items) {

            int updatedRows = inventoryRepository.releaseStock(
                    item.getProductId(),
                    item.getQuantity()
            );

            if (updatedRows == 0) {
                throw new IllegalStateException(
                        "Could not release reserved stock for product "
                                + item.getProductId()
                );
            }

            // 9. Record the stock movement.
            movementRepository.save(
                    new StockMovement(
                            item.getProductId(),
                            MovementType.RELEASED,
                            item.getQuantity(),
                            reservationKey,
                            "Reservation released"
                    )
            );
        }

        // 10. Return the updated reservation.
        return toReservationResponse(reservation);
    }


    // =====================================
    // COMMIT RESERVATION
    // =====================================


    @Transactional
    public ReservationResponse commitReservation(String reservationKey) {

        // 1. Find and lock the reservation record.
        StockReservation reservation =
                reservationRepository.findByReservationKey(reservationKey)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Reservation not found"
                        ));

        // 2. If already committed, return the existing result.
        if (reservation.getStatus() == ReservationStatus.COMMITTED) {
            return toReservationResponse(reservation);
        }

        // 3. Only active reservations can be committed.
        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only active reservations can be committed"
            );
        }

        // 4. Copy items before bulk updates.
        List<StockReservationItem> items =
                List.copyOf(reservation.getItems());

        // 5. Change status before the first bulk UPDATE.
        reservation.changeStatus(ReservationStatus.COMMITTED);

        // 6. Commit reserved stock.
        for (StockReservationItem item : items) {

            int updatedRows = inventoryRepository.commitStock(
                    item.getProductId(),
                    item.getQuantity()
            );

            if (updatedRows == 0) {
                throw new IllegalStateException(
                        "Could not commit reserved stock for product "
                                + item.getProductId()
                );
            }

            // 7. Record the stock movement.
            movementRepository.save(
                    new StockMovement(
                            item.getProductId(),
                            MovementType.COMMITTED,
                            item.getQuantity(),
                            reservationKey,
                            "Reservation committed"
                    )
            );
        }

        // 8. Return the updated reservation.
        return toReservationResponse(reservation);
    }

    // =====================================
    // HELPERS
    // =====================================

    private StockReservation getReservation(String reservationKey) {

        return reservationRepository
                .findByReservationKey(reservationKey)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reservation not found"
                ));
    }

    private Map<Long, Integer> normalizeItems(
            List<ReservationItemRequest> items) {

        Map<Long, Integer> result = items.stream()
                .collect(Collectors.toMap(
                        ReservationItemRequest::productId,
                        ReservationItemRequest::quantity,
                        (first, second) -> {
                            throw new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "Duplicate product IDs are not allowed"
                            );
                        }
                ));

        return result.entrySet()
                .stream()
                .sorted(Map.Entry.comparingByKey())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (first, second) -> first,
                        java.util.LinkedHashMap::new
                ));
    }

    private Map<Long, Integer> toQuantityMap(
            StockReservation reservation) {

        return reservation.getItems()
                .stream()
                .collect(Collectors.toMap(
                        StockReservationItem::getProductId,
                        StockReservationItem::getQuantity
                ));
    }

    private InventoryResponse toInventoryResponse(
            Inventory inventory) {

        return new InventoryResponse(
                inventory.getProductId(),
                inventory.getAvailableQuantity(),
                inventory.getReservedQuantity(),
                inventory.getTotalQuantity()
        );
    }

    private ReservationResponse toReservationResponse(
            StockReservation reservation) {

        List<ReservationItemResponse> items =
                reservation.getItems()
                        .stream()
                        .map(item -> new ReservationItemResponse(
                                item.getProductId(),
                                item.getQuantity()
                        ))
                        .toList();

        return new ReservationResponse(
                reservation.getReservationKey(),
                reservation.getStatus(),
                items
        );
    }

    @Transactional(readOnly = true)
    public ReservationResponse getReservationDetails(String reservationKey) {

        StockReservation reservation = getReservation(reservationKey);

        return toReservationResponse(reservation);
    }
}