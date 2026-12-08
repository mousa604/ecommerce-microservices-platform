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

        Map<Long, Integer> requestedItems =
                normalizeItems(request.items());

        // Idempotency check
        var existing = reservationRepository.findByReservationKey(
                request.reservationKey()
        );

        if (existing.isPresent()) {

            StockReservation reservation = existing.get();

            if (!toQuantityMap(reservation).equals(requestedItems)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Reservation key was already used with different items"
                );
            }

            return toReservationResponse(reservation);
        }

        StockReservation reservation = new StockReservation(
                request.reservationKey()
        );

        requestedItems.forEach((productId, quantity) ->
                reservation.addItem(
                        new StockReservationItem(productId, quantity)
                )
        );

        // Save reservation and its items first.
        reservationRepository.saveAndFlush(reservation);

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

        return toReservationResponse(reservation);
    }

    // =====================================
    // RELEASE RESERVATION
    // =====================================

    @Transactional
    public ReservationResponse releaseReservation(String reservationKey) {

        StockReservation reservation = getReservation(reservationKey);

        if (reservation.getStatus() == ReservationStatus.RELEASED) {
            return toReservationResponse(reservation);
        }

        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only active reservations can be released"
            );
        }

        // The stock UPDATE queries use clearAutomatically = true, which detaches
        // `reservation`. Load the items and change the status BEFORE the first
        // UPDATE so flushAutomatically persists the new status.
        List<StockReservationItem> items = List.copyOf(reservation.getItems());
        reservation.changeStatus(ReservationStatus.RELEASED);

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

        return toReservationResponse(reservation);
    }

    // =====================================
    // COMMIT RESERVATION
    // =====================================

    @Transactional
    public ReservationResponse commitReservation(String reservationKey) {

        StockReservation reservation = getReservation(reservationKey);

        if (reservation.getStatus() == ReservationStatus.COMMITTED) {
            return toReservationResponse(reservation);
        }

        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only active reservations can be committed"
            );
        }

        // See releaseReservation: change the status before the first UPDATE.
        List<StockReservationItem> items = List.copyOf(reservation.getItems());
        reservation.changeStatus(ReservationStatus.COMMITTED);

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
}