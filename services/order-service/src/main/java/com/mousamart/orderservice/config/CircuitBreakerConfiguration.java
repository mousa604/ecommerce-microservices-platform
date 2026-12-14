
package com.mousamart.orderservice.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.time.Duration;

@Configuration
public class CircuitBreakerConfiguration {

    private static final Logger log =
            LoggerFactory.getLogger(CircuitBreakerConfiguration.class);

    @Bean
    public CircuitBreaker inventoryReservationCircuitBreaker(

            @Value("${app.circuit-breaker.inventory.sliding-window-size}")
            int slidingWindowSize,

            @Value("${app.circuit-breaker.inventory.minimum-number-of-calls}")
            int minimumNumberOfCalls,

            @Value("${app.circuit-breaker.inventory.failure-rate-threshold}")
            float failureRateThreshold,

            @Value("${app.circuit-breaker.inventory.wait-duration-in-open-state}")
            Duration waitDuration,

            @Value("${app.circuit-breaker.inventory.permitted-number-of-calls-in-half-open-state}")
            int permittedCallsInHalfOpenState

    ) {

        CircuitBreakerConfig config = CircuitBreakerConfig.custom()

                .slidingWindowSize(slidingWindowSize)

                .minimumNumberOfCalls(minimumNumberOfCalls)

                .failureRateThreshold(failureRateThreshold)

                .waitDurationInOpenState(waitDuration)

                .permittedNumberOfCallsInHalfOpenState(
                        permittedCallsInHalfOpenState
                )

                .recordException(this::isFailure)

                .build();

        CircuitBreaker circuitBreaker =
                CircuitBreaker.of("inventoryReservation", config);

        circuitBreaker.getEventPublisher()
                .onStateTransition(event ->
                        log.warn(
                                "Inventory Circuit Breaker state changed: {}",
                                event.getStateTransition()
                        )
                );

        circuitBreaker.getEventPublisher()
                .onError(event ->
                        log.error(
                                "Inventory Circuit Breaker recorded an error: {}",
                                event.getThrowable().toString()
                        )
                );

        return circuitBreaker;
    }

    private boolean isFailure(Throwable exception) {

        return exception instanceof ResourceAccessException
                || exception instanceof HttpServerErrorException;
    }
}
