package com.mousamart.cartservice.controller;

import com.mousamart.cartservice.dto.CartDtos.*;
import com.mousamart.cartservice.service.CartService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    // Get current user's cart
    @GetMapping
    public CartResponse getCart(
            @AuthenticationPrincipal Jwt jwt) {

        return cartService.getCart(jwt.getSubject());
    }

    // Add item
    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public CartResponse addItem(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AddCartItemRequest request) {

        return cartService.addItem(
                jwt.getSubject(),
                request
        );
    }

    // Update item quantity
    @PatchMapping("/items/{productId}")
    public CartResponse updateItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long productId,
            @Valid @RequestBody UpdateCartItemRequest request) {

        return cartService.updateItem(
                jwt.getSubject(),
                productId,
                request
        );
    }

    // Remove item
    @DeleteMapping("/items/{productId}")
    public CartResponse removeItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long productId) {

        return cartService.removeItem(
                jwt.getSubject(),
                productId
        );
    }

    // Clear cart
    @DeleteMapping
    public CartResponse clearCart(
            @AuthenticationPrincipal Jwt jwt) {

        return cartService.clearCart(jwt.getSubject());
    }
}