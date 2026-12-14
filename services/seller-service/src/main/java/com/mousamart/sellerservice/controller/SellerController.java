package com.mousamart.sellerservice.controller;

import com.mousamart.sellerservice.dto.SellerDtos.*;
import com.mousamart.sellerservice.entity.SellerStatus;
import com.mousamart.sellerservice.service.SellerService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/sellers")
public class SellerController {

    private final SellerService sellerService;

    public SellerController(SellerService sellerService) {
        this.sellerService = sellerService;
    }

    // =========================
    // APPLY AS SELLER
    // =========================

    @PostMapping("/applications")
    public ResponseEntity<SellerResponse> apply(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ApplicationRequest request) {

        Long accountId = Long.valueOf(jwt.getSubject());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(sellerService.apply(accountId, request));
    }

    // =========================
    // GET MY STORE
    // =========================

    @GetMapping("/me")
    public ResponseEntity<SellerResponse> getMyStore(
            @AuthenticationPrincipal Jwt jwt) {

        Long accountId = Long.valueOf(jwt.getSubject());

        return ResponseEntity.ok(
                sellerService.getMyStore(accountId)
        );
    }

    // =========================
    // UPDATE MY STORE
    // =========================

    @PutMapping("/me/store")
    public ResponseEntity<SellerResponse> updateMyStore(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateStoreRequest request) {

        Long accountId = Long.valueOf(jwt.getSubject());

        return ResponseEntity.ok(
                sellerService.updateMyStore(accountId, request)
        );
    }

    // =========================
    // PUBLIC STORE
    // =========================

    @GetMapping("/public/{sellerId}")
    public ResponseEntity<SellerResponse> getPublicStore(
            @PathVariable Long sellerId) {

        return ResponseEntity.ok(
                sellerService.getPublicStore(sellerId)
        );
    }

    // =========================
    // ADMIN: GET SELLERS
    // =========================

    @GetMapping("/admin/sellers")
    public ResponseEntity<Page<SellerResponse>> getSellers(
            @RequestParam(required = false)
            SellerStatus status,

            @PageableDefault(size = 20, sort = "createdAt")
            Pageable pageable) {

        return ResponseEntity.ok(
                sellerService.getSellers(status, pageable)
        );
    }

    // =========================
    // ADMIN: CHANGE STATUS
    // =========================

    @PatchMapping("/admin/sellers/{sellerId}/status")
    public ResponseEntity<SellerResponse> changeStatus(
            @PathVariable Long sellerId,
            @Valid @RequestBody StatusRequest request) {

        return ResponseEntity.ok(
                sellerService.changeStatus(sellerId, request)
        );
    }
}