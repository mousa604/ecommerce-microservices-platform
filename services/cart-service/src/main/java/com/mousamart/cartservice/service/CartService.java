package com.mousamart.cartservice.service;

import com.mousamart.cartservice.client.CatalogClient;
import com.mousamart.cartservice.client.InventoryClient;
import com.mousamart.cartservice.dto.CartDtos.*;
import com.mousamart.cartservice.entity.Cart;
import com.mousamart.cartservice.entity.CartItem;
import com.mousamart.cartservice.repository.CartRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class CartService {

    private final CartRepository cartRepository;
    private final CatalogClient catalogClient;
    private final InventoryClient inventoryClient;

    public CartService(
            CartRepository cartRepository,
            CatalogClient catalogClient,
            InventoryClient inventoryClient) {

        this.cartRepository = cartRepository;
        this.catalogClient = catalogClient;
        this.inventoryClient = inventoryClient;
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
        validateProductIsPurchasable(request.productId());

        Cart cart = getOrCreateCart(accountId);

        CartItem existingItem = cart.getItems()
                .stream()
                .filter(item ->
                        item.getProductId().equals(request.productId()))
                .findFirst()
                .orElse(null);


        int newQuantity = 0;
        if (existingItem != null) {

            newQuantity = existingItem.getQuantity() + request.quantity();

            if (newQuantity > 999) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Maximum quantity per product is 999"
                );
            }
            validateStockAvailable(request.productId(), newQuantity);

            existingItem.updateQuantity(newQuantity);

        } else {
            validateStockAvailable(request.productId(), newQuantity);

            CartItem newItem = new CartItem(
                    request.productId(),
                    request.quantity()
            );


            cart.addItem(newItem);
        }

        Cart savedCart = cartRepository.save(cart);

        return mapToResponse(savedCart);
    }

    private void validateProductIsPurchasable(Long productId) {

        CatalogClient.ProductInfo product;

        try {
            product = catalogClient.getPublishedProduct(productId);

        } catch (HttpClientErrorException.NotFound exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Product is not available for purchase",
                    exception
            );

        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Could not communicate with Catalog Service",
                    exception
            );
        }

        if (product == null || !"ACTIVE".equalsIgnoreCase(product.status())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Product is not available for purchase"
            );
        }
    }

    // Update item quantity
    public CartResponse updateItem(
            String accountId,
            Long productId,
            UpdateCartItemRequest request) {

        Cart cart = findCart(accountId);

        CartItem item = findCartItem(cart, productId);
        validateStockAvailable(productId, request.quantity());

        item.updateQuantity(request.quantity());

        return mapToResponse(cartRepository.save(cart));
    }

    // The requested TOTAL quantity must not exceed the available stock.
    private void validateStockAvailable(Long productId, int requestedQuantity) {

        InventoryClient.StockInfo stock;

        try {
            stock = inventoryClient.getStock(productId);

        } catch (HttpClientErrorException.NotFound exception) {
            // No inventory record = nothing in stock.
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product is out of stock",
                    exception
            );

        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Could not communicate with Inventory Service",
                    exception
            );
        }

        int available = stock == null || stock.availableQuantity() == null
                ? 0
                : stock.availableQuantity();

        if (available <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product is out of stock"
            );
        }

        if (requestedQuantity > available) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Requested quantity exceeds available stock (available: " + available + ")"
            );
        }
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