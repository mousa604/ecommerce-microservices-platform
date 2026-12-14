package com.mousamart.userservice.controller;

import com.mousamart.userservice.dto.UserDtos.*;
import com.mousamart.userservice.service.UserService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // =========================
    // GET MY PROFILE
    // =========================

    @GetMapping("/me")
    public ResponseEntity<ProfileResponse> getMyProfile(
            @AuthenticationPrincipal Jwt jwt) {

        Long accountId = Long.valueOf(jwt.getSubject());

        return ResponseEntity.ok(
                userService.getMyProfile(accountId)
        );
    }

    // =========================
    // CREATE OR UPDATE PROFILE
    // =========================

    @PutMapping("/me")
    public ResponseEntity<ProfileResponse> saveMyProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ProfileRequest request) {

        Long accountId = Long.valueOf(jwt.getSubject());

        return ResponseEntity.ok(
                userService.saveMyProfile(accountId, request)
        );
    }

    // =========================
    // ADD ADDRESS
    // =========================

    @PostMapping("/me/addresses")
    public ResponseEntity<AddressResponse> addAddress(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AddressRequest request) {

        Long accountId = Long.valueOf(jwt.getSubject());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(userService.addAddress(accountId, request));
    }

    // =========================
    // GET MY ADDRESSES
    // =========================

    @GetMapping("/me/addresses")
    public ResponseEntity<List<AddressResponse>> getMyAddresses(
            @AuthenticationPrincipal Jwt jwt) {

        Long accountId = Long.valueOf(jwt.getSubject());

        return ResponseEntity.ok(
                userService.getMyAddresses(accountId)
        );
    }

    // =========================
    // UPDATE ADDRESS
    // =========================

    @PutMapping("/me/addresses/{addressId}")
    public ResponseEntity<AddressResponse> updateAddress(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long addressId,
            @Valid @RequestBody AddressRequest request) {

        Long accountId = Long.valueOf(jwt.getSubject());

        return ResponseEntity.ok(
                userService.updateAddress(
                        accountId,
                        addressId,
                        request
                )
        );
    }

    // =========================
    // SET DEFAULT ADDRESS
    // =========================

    @PatchMapping("/me/addresses/{addressId}/default")
    public ResponseEntity<AddressResponse> setDefaultAddress(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long addressId) {

        Long accountId = Long.valueOf(jwt.getSubject());

        return ResponseEntity.ok(
                userService.setDefaultAddress(
                        accountId,
                        addressId
                )
        );
    }

    // =========================
    // DELETE ADDRESS
    // =========================

    @DeleteMapping("/me/addresses/{addressId}")
    public ResponseEntity<MessageResponse> deleteAddress(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long addressId) {

        Long accountId = Long.valueOf(jwt.getSubject());

        return ResponseEntity.ok(
                userService.deleteAddress(
                        accountId,
                        addressId
                )
        );
    }
}