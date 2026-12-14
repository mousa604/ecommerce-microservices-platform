package com.mousamart.inventoryservice.controller;

import com.mousamart.inventoryservice.dto.InventoryDtos.*;
import com.mousamart.inventoryservice.service.InventoryService;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    // Create inventory for a product
    @PostMapping
    public ResponseEntity<InventoryResponse> createInventory(
            @Valid @RequestBody CreateInventoryRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(inventoryService.createInventory(request));
    }

    // Get product inventory
    @GetMapping("/{productId}")
    public ResponseEntity<InventoryResponse> getInventory(
            @PathVariable Long productId) {

        return ResponseEntity.ok(
                inventoryService.getInventory(productId)
        );
    }

    // Increase or decrease available stock
    @PostMapping("/{productId}/adjust")
    public ResponseEntity<InventoryResponse> adjustStock(
            @PathVariable Long productId,
            @Valid @RequestBody AdjustStockRequest request) {

        return ResponseEntity.ok(
                inventoryService.adjustStock(productId, request)
        );
    }

    // Reserve stock
    @PostMapping("/reservations")
    public ResponseEntity<ReservationResponse> reserveStock(
            @Valid @RequestBody ReserveRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(inventoryService.reserveStock(request));
    }

    // Release reservation
    @PostMapping("/reservations/{reservationKey}/release")
    public ResponseEntity<ReservationResponse> releaseReservation(
            @PathVariable String reservationKey) {

        return ResponseEntity.ok(
                inventoryService.releaseReservation(reservationKey)
        );
    }

    // Commit reservation
    @PostMapping("/reservations/{reservationKey}/commit")
    public ResponseEntity<ReservationResponse> commitReservation(
            @PathVariable String reservationKey) {

        return ResponseEntity.ok(
                inventoryService.commitReservation(reservationKey)
        );
    }

    @Value("${app.security.internal-service-key}")
    private String internalServiceKey;

    private void validateInternalKey(String suppliedKey) {

        if (suppliedKey == null
                || suppliedKey.isBlank()
                || internalServiceKey == null
                || internalServiceKey.isBlank()
                || !java.security.MessageDigest.isEqual(
                internalServiceKey.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8
                ),
                suppliedKey.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8
                )
        )) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid internal service key"
            );
        }
    }

    @PostMapping("/internal/v1/inventory/reservations")
    public ReservationResponse internalReserve(
            @RequestHeader(
                    value = "X-Internal-Service-Key",
                    required = false
            ) String key,
            @Valid @RequestBody ReserveRequest request) throws InterruptedException {

        validateInternalKey(key);

        return inventoryService.reserveStock(request);
    }

    @PostMapping("/internal/v1/inventory/reservations/{reservationKey}/release")
    public ReservationResponse internalRelease(
            @RequestHeader(
                    value = "X-Internal-Service-Key",
                    required = false
            ) String key,
            @PathVariable String reservationKey) {

        validateInternalKey(key);

        return inventoryService.releaseReservation(reservationKey);
    }

    @PostMapping("/internal/v1/inventory/reservations/{reservationKey}/commit")
    public ReservationResponse internalCommit(
            @RequestHeader(
                    value = "X-Internal-Service-Key",
                    required = false
            ) String key,
            @PathVariable String reservationKey) {

        validateInternalKey(key);

        return inventoryService.commitReservation(reservationKey);
    }

    @GetMapping("/internal/v1/inventory/reservations/{reservationKey}")
    public ReservationResponse internalGetReservation(
            @RequestHeader(
                    value = "X-Internal-Service-Key",
                    required = false
            ) String key,
            @PathVariable String reservationKey) {

        validateInternalKey(key);

        return inventoryService.getReservationDetails(reservationKey);
    }
}