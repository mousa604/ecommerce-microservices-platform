package com.mousamart.cartservice.service;

import com.mousamart.cartservice.dto.CartDtos.*;
import com.mousamart.cartservice.entity.Cart;
import com.mousamart.cartservice.entity.CartItem;
import com.mousamart.cartservice.repository.CartRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class CartService {

    private final CartRepository cartRepository;

    public CartService(CartRepository cartRepository) {
        this.cartRepository = cartRepository;
    }

    // Get current user's cart
    @Transactional(readOnly = true)
    public CartResponse getCart(String accountId) {

        Cart cart = cartRepository.findByAccountId(accountId)
                .orElse(null);

        if (cart == null) {
            return createCartResponseWithoutSaving(accountId);
        }

        return mapToResponse(cart);
    }

    // Add item to cart
    public CartResponse addItem(
            String accountId,
            AddCartItemRequest request) {

        Cart cart = getOrCreateCart(accountId);

        CartItem existingItem = cart.getItems()
                .stream()
                .filter(item ->
                        item.getProductId().equals(request.productId()))
                .findFirst()
                .orElse(null);

        if (existingItem != null) {

            int newQuantity =
                    existingItem.getQuantity() + request.quantity();

            if (newQuantity > 999) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Maximum quantity per product is 999"
                );
            }

            existingItem.updateQuantity(newQuantity);

        } else {

            CartItem newItem = new CartItem(
                    request.productId(),
                    request.quantity()
            );

            cart.addItem(newItem);
        }

        Cart savedCart = cartRepository.save(cart);

        return mapToResponse(savedCart);
    }

    // Update item quantity
    public CartResponse updateItem(
            String accountId,
            Long productId,
            UpdateCartItemRequest request) {

        Cart cart = findCart(accountId);

        CartItem item = findCartItem(cart, productId);

        item.updateQuantity(request.quantity());

        return mapToResponse(cartRepository.save(cart));
    }

    // Remove one item
    public CartResponse removeItem(
            String accountId,
            Long productId) {

        Cart cart = findCart(accountId);

        CartItem item = findCartItem(cart, productId);

        cart.removeItem(item);

        return mapToResponse(cartRepository.save(cart));
    }

    // Clear entire cart
    public CartResponse clearCart(String accountId) {

        Cart cart = findCart(accountId);

        List<CartItem> items = List.copyOf(cart.getItems());

        for (CartItem item : items) {
            cart.removeItem(item);
        }

        return mapToResponse(cartRepository.save(cart));
    }

    // Get existing cart or create new one
    private Cart getOrCreateCart(String accountId) {

        return cartRepository.findByAccountId(accountId)
                .orElseGet(() ->
                        cartRepository.save(new Cart(accountId))
                );
    }

    // Find user's cart
    private Cart findCart(String accountId) {

        return cartRepository.findByAccountId(accountId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Cart not found"
                        )
                );
    }

    // Find product inside cart
    private CartItem findCartItem(
            Cart cart,
            Long productId) {

        return cart.getItems()
                .stream()
                .filter(item ->
                        item.getProductId().equals(productId))
                .findFirst()
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Product not found in cart"
                        )
                );
    }

    // Map Entity to Response
    private CartResponse mapToResponse(Cart cart) {

        List<CartItemResponse> items = cart.getItems()
                .stream()
                .map(item -> new CartItemResponse(
                        item.getProductId(),
                        item.getQuantity()
                ))
                .toList();

        int totalItems = items.stream()
                .mapToInt(CartItemResponse::quantity)
                .sum();

        return new CartResponse(
                cart.getId(),
                cart.getAccountId(),
                items,
                totalItems,
                cart.getCreatedAt(),
                cart.getUpdatedAt()
        );
    }

    private CartResponse createCartResponseWithoutSaving(
            String accountId) {

        return new CartResponse(
                null,
                accountId,
                List.of(),
                0,
                null,
                null
        );
    }
}