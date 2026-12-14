package com.mousamart.orderservice.service;

import com.mousamart.orderservice.client.*;
import com.mousamart.orderservice.dto.OrderDtos.*;
import com.mousamart.orderservice.entity.*;
import com.mousamart.orderservice.exception.InventoryServiceUnavailableException;
import com.mousamart.orderservice.messaging.NotificationEventPublisher;
import com.mousamart.orderservice.repository.OrderRepository;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.client.RestClientException;

import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartClient cartClient;
    private final CatalogClient catalogClient;
    private final InventoryClient inventoryClient;
    private final PaymentClient paymentClient;

    private final BigDecimal shippingFee;
    private final NotificationEventPublisher notificationPublisher;


    public OrderService(
            OrderRepository orderRepository,
            CartClient cartClient,
            CatalogClient catalogClient,
            InventoryClient inventoryClient, PaymentClient paymentClient,
            @Value("${app.order.default-shipping-fee:0.00}")
            BigDecimal shippingFee, NotificationEventPublisher notificationPublisher) {

        this.orderRepository = orderRepository;
        this.cartClient = cartClient;
        this.catalogClient = catalogClient;
        this.inventoryClient = inventoryClient;
        this.paymentClient = paymentClient;
        this.shippingFee = shippingFee;
        this.notificationPublisher = notificationPublisher;
    }

    // Checkout
    public OrderResponse checkout(
            String accountId,
            String accessToken,
            String idempotencyKey,
            CheckoutRequest request) {

        if (idempotencyKey == null ||
                idempotencyKey.isBlank() ||
                idempotencyKey.length() > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid Idempotency-Key header is required"
            );
        }

        Optional<Order> existing =
                orderRepository.findByIdempotencyKey(idempotencyKey);

        if (existing.isPresent()) {

            Order oldOrder = existing.get();

            if (!oldOrder.getAccountId().equals(accountId)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key belongs to another account"
                );
            }

            // Retry payment creation safely if checkout was interrupted.
            if (oldOrder.getStatus() == OrderStatus.PENDING_PAYMENT) {

                try {
                    paymentClient.createPayment(
                            oldOrder.getId(),
                            oldOrder.getAccountId(),
                            oldOrder.getTotalAmount(),
                            oldOrder.getCurrency()
                    );

                } catch (RestClientException exception) {

                    throw new ResponseStatusException(
                            HttpStatus.SERVICE_UNAVAILABLE,
                            "Order exists, but payment initialization is unavailable"
                    );
                }
            }

            return mapToResponse(oldOrder);
        }

        // 1. Get cart
        CartResponse cart = cartClient.getCart(accessToken);

        if (cart == null ||
                cart.items() == null ||
                cart.items().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cart is empty"
            );
        }

        // 2. Fetch current product details
        List<ProductResponse> products = cart.items()
                .stream()
                .map(item -> catalogClient.getProduct(item.productId()))
                .toList();

        Map<Long, ProductResponse> productsById = products
                .stream()
                .collect(Collectors.toMap(
                        ProductResponse::id,
                        product -> product
                ));

        // 3. Validate products and calculate subtotal
        String currency = null;

        BigDecimal subtotal = BigDecimal.ZERO;

        Map<Long, List<CartItemData>> sellerItems =
                new LinkedHashMap<>();

        for (CartItemData cartItem : cart.items()) {

            ProductResponse product =
                    productsById.get(cartItem.productId());

            if (product == null ||
                    product.price() == null ||
                    product.sellerId() == null) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Invalid product data"
                );
            }

            if (!"ACTIVE".equalsIgnoreCase(product.status())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Product is not available: " + product.id()
                );
            }

            if (product.price().compareTo(BigDecimal.ZERO) < 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Invalid product price"
                );
            }

            if (product.currency() == null ||
                    product.currency().isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Product currency is missing"
                );
            }

            if (currency == null) {
                currency = product.currency();
            } else if (!currency.equalsIgnoreCase(product.currency())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Products with different currencies cannot be checked out together"
                );
            }

            BigDecimal lineTotal = product.price()
                    .multiply(BigDecimal.valueOf(cartItem.quantity()));

            subtotal = subtotal.add(lineTotal);

            sellerItems.computeIfAbsent(
                    product.sellerId(),
                    ignored -> new ArrayList<>()
            ).add(cartItem);
        }

        // 4. Calculate total
        BigDecimal discount = BigDecimal.ZERO;

        BigDecimal totalAmount = subtotal
                .add(shippingFee)
                .subtract(discount);

        // 5. Generate order number
        String orderNumber = "MM-" +
                UUID.randomUUID().toString().replace("-", "")
                        .substring(0, 16).toUpperCase();

        // 6. Create order aggregate
        Order order = new Order(
                accountId,
                orderNumber,
                idempotencyKey,
                subtotal,
                shippingFee,
                discount,
                totalAmount,
                currency,
                request.shippingAddress().toSnapshot()
        );

        // 7. Split order by seller
        for (Map.Entry<Long, List<CartItemData>> entry :
                sellerItems.entrySet()) {

            Long sellerId = entry.getKey();

            SellerOrder sellerOrder =
                    new SellerOrder(sellerId);

            for (CartItemData cartItem : entry.getValue()) {

                ProductResponse product =
                        productsById.get(cartItem.productId());

                OrderItem item = new OrderItem(
                        product.id(),
                        product.name(),
                        product.sku(),
                        product.price(),
                        cartItem.quantity()
                );

                sellerOrder.addItem(item);
            }

            order.addSellerOrder(sellerOrder);
        }

        order.addHistory(
                null,
                OrderStatus.PENDING,
                "Order created"
        );

        // 8. Persist order before external reservation
        Order savedOrder = orderRepository.saveAndFlush(order);

        String reservationKey = savedOrder.getOrderNumber();

        savedOrder.setReservationKey(reservationKey);

        savedOrder.setReservationKey(reservationKey);

        try {

            // 9. Reserve inventory
            List<InventoryItemRequest> reservationItems =
                    cart.items()
                            .stream()
                            .map(item -> new InventoryItemRequest(
                                    item.productId(),
                                    item.quantity()
                            ))
                            .toList();

            inventoryClient.reserve(
                    new InventoryReserveRequest(
                            reservationKey,
                            reservationItems
                    )
            );

            // 10. Reservation successful
            savedOrder.updateStatus(
                    OrderStatus.PENDING_PAYMENT,
                    SagaStatus.PAYMENT_PENDING,
                    "INVENTORY_RESERVED",
                    null
            );

            savedOrder.addHistory(
                    OrderStatus.PENDING_PAYMENT,
                    OrderStatus.PENDING_PAYMENT,
                    "Inventory reservation completed"
            );

            savedOrder = orderRepository.saveAndFlush(savedOrder);

            try {

                paymentClient.createPayment(
                        savedOrder.getId(),
                        savedOrder.getAccountId(),
                        savedOrder.getTotalAmount(),
                        savedOrder.getCurrency()
                );

            } catch (RestClientException exception) {

                // Inventory remains reserved.
                // A retry with the same Idempotency-Key can initialize payment.

                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Order created and inventory reserved, but payment initialization failed"
                );
            }


    } catch (InventoryServiceUnavailableException ex) {

        compensateFailedReservation(
                savedOrder,
                reservationKey,
                "Inventory service is unavailable"
        );

        throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Inventory service is currently unavailable",
                ex
        );

        } catch (RestClientException ex) {

            compensateFailedReservation(
                    savedOrder,
                    reservationKey,
                    "Inventory reservation failed"
            );

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Unable to reserve inventory",
                    ex
            );
        }


    // 11. Clear cart after successful reservation.
        // Failure to clear the cart must not cancel an existing order.
        try {
            cartClient.clearCart(accessToken);
        } catch (RestClientException ignored) {
            // The order remains valid. Cart cleanup can be retried.
        }

        return mapToResponse(savedOrder);
    }

    private void compensateFailedReservation(
            Order order,
            String reservationKey,
            String failureReason
    ) {

        try {

            // 1. Try to release inventory.
            inventoryClient.release(reservationKey);

            // 2. Compensation succeeded.
            order.updateStatus(
                    OrderStatus.CANCELLED,
                    SagaStatus.FAILED,
                    "INVENTORY_COMPENSATED",
                    failureReason
            );

            orderRepository.saveAndFlush(order);

        } catch (RestClientException exception) {

            // 3. Compensation result is unknown or failed.
            order.updateStatus(
                    OrderStatus.PENDING,
                    SagaStatus.COMPENSATION_PENDING,
                    "INVENTORY_COMPENSATION_PENDING",
                    "Inventory release could not be confirmed: " + failureReason
            );

            orderRepository.saveAndFlush(order);

        }
    }

    // Get one order
    @Transactional(readOnly = true)
    public OrderResponse getOrder(
            Long orderId,
            String accountId) {

        Order order = orderRepository
                .findByIdAndAccountId(orderId, accountId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Order not found"
                        )
                );

        return mapToResponse(order);
    }

    // Get current user's orders
    @Transactional(readOnly = true)
    public List<OrderResponse> getMyOrders(String accountId) {

        return orderRepository
                .findAllByAccountIdOrderByCreatedAtDesc(accountId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Handle payment result
    @Transactional
    public OrderResponse handlePaymentResult(
            Long orderId,
            PaymentResultRequest request) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Order not found"
                        )
                );

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            return mapToResponse(order);
        }

        if (request.status() == PaymentResult.UNKNOWN) {
            // Never release stock because a payment result is unknown.
            return mapToResponse(order);
        }

        String reservationKey = order.getReservationKey();

        try {

            if (request.status() == PaymentResult.SUCCESS) {

                inventoryClient.commit(reservationKey);

                order.updateStatus(
                        OrderStatus.CONFIRMED,
                        SagaStatus.COMPLETED,
                        "PAYMENT_CONFIRMED",
                        null
                );
                notificationPublisher.orderConfirmed(order);

            } else {

                inventoryClient.release(reservationKey);

                order.updateStatus(
                        OrderStatus.PAYMENT_FAILED,
                        SagaStatus.FAILED,
                        "PAYMENT_FAILED",
                        request.reason() != null
                                ? request.reason()
                                : "Payment failed"
                );
                notificationPublisher.paymentFailed(
                        order,
                        request.reason() != null ? request.reason() : "Payment failed");
            }

            return mapToResponse(orderRepository.saveAndFlush(order));

        } catch (RestClientException exception) {

            // Do not pretend the compensation succeeded.
            orderRepository.saveAndFlush(order);

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to complete inventory operation. Reconciliation is required."
            );
        }
    }

    // Map Entity to Response
    private OrderResponse mapToResponse(Order order) {

        List<SellerOrderResponse> sellerResponses =
                order.getSellerOrders()
                        .stream()
                        .map(sellerOrder -> {

                            List<OrderItemResponse> items =
                                    sellerOrder.getItems()
                                            .stream()
                                            .map(item ->
                                                    new OrderItemResponse(
                                                            item.getId(),
                                                            item.getProductId(),
                                                            item.getProductName(),
                                                            item.getSku(),
                                                            item.getUnitPrice(),
                                                            item.getQuantity(),
                                                            item.getLineTotal()
                                                    )
                                            )
                                            .toList();

                            return new SellerOrderResponse(
                                    sellerOrder.getSellerId(),
                                    sellerOrder.getStatus(),
                                    items
                            );
                        })
                        .toList();

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getAccountId(),
                order.getSubtotal(),
                order.getShippingFee(),
                order.getDiscount(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getStatus(),
                order.getSagaStatus(),
                order.getShippingAddressSnapshot(),
                sellerResponses,
                order.getFailureReason(),
                order.getCreatedAt()
        );
    }
}