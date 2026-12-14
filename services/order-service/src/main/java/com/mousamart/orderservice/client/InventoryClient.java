
package com.mousamart.orderservice.client;

import com.mousamart.orderservice.dto.OrderDtos.*;

import com.mousamart.orderservice.exception.InventoryServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.retry.Retry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;

import org.springframework.beans.factory.annotation.Qualifier;

@Component
public class InventoryClient {

    private final RestClient restClient;
    private final String internalKey;
    private final Retry inventoryReservationRetry;
    private final CircuitBreaker inventoryReservationCircuitBreaker;

    private static final Logger log =
            LoggerFactory.getLogger(InventoryClient.class);

    public InventoryClient(
            RestClient.Builder builder,

            @Value("${app.clients.inventory-base-url}")
            String baseUrl,

            @Value("${app.security.internal-service-key}")
            String internalKey,

            @Qualifier("inventoryReservationRetry")
            Retry inventoryReservationRetry,

            @Qualifier("inventoryReservationCircuitBreaker")
            CircuitBreaker inventoryReservationCircuitBreaker
    ) {

        this.restClient = builder.baseUrl(baseUrl).build();

        this.internalKey = internalKey;

        this.inventoryReservationRetry = inventoryReservationRetry;

        this.inventoryReservationCircuitBreaker =
                inventoryReservationCircuitBreaker;
    }

    public InventoryReservationResponse reserve(
            InventoryReserveRequest request
    ) {

        try {

            return CircuitBreaker.decorateSupplier(
                    inventoryReservationCircuitBreaker,

                    Retry.decorateSupplier(
                            inventoryReservationRetry,

                            () -> restClient.post()
                                    .uri("/api/v1/inventory/internal/v1/inventory/reservations")
                                    .header("X-Internal-Service-Key", internalKey)
                                    .body(request)
                                    .retrieve()
                                    .body(InventoryReservationResponse.class)
                    )

            ).get();

        } catch (
                ResourceAccessException
                | HttpServerErrorException
                | CallNotPermittedException ex
        ) {

            return reserveFallback(request, ex);
        }
    }

    private InventoryReservationResponse reserveFallback(
            InventoryReserveRequest request,
            RuntimeException exception
    ) {

        log.error(
                "Inventory reservation failed. Reservation key: {}. Reason: {}",
                request.reservationKey(),
                exception.getMessage(),
                exception
        );

        throw new InventoryServiceUnavailableException(
                "Inventory service is currently unavailable",
                exception
        );
    }

    public void release(String reservationKey) {

        restClient.post()
                .uri(
                        "/api/v1/inventory/internal/v1/inventory/reservations/{key}/release",
                        reservationKey
                )
                .header("X-Internal-Service-Key", internalKey)
                .retrieve()
                .toBodilessEntity();
    }

    public void commit(String reservationKey) {

        restClient.post()
                .uri(
                        "/api/v1/inventory/internal/v1/inventory/reservations/{key}/commit",
                        reservationKey
                )
                .header("X-Internal-Service-Key", internalKey)
                .retrieve()
                .toBodilessEntity();
    }
}
