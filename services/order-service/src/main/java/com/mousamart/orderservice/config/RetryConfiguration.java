
package com.mousamart.orderservice.config;

import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.net.ConnectException;
import java.net.http.HttpConnectTimeoutException;
import java.time.Duration;

@Configuration
public class RetryConfiguration {

    private static final Logger log =
            LoggerFactory.getLogger(RetryConfiguration.class);

    @Bean
    public Retry inventoryReservationRetry(

            @Value("${app.retry.inventory.max-attempts}")
            int maxAttempts,

            @Value("${app.retry.inventory.wait-duration}")
            Duration waitDuration
    ) {

        RetryConfig config = RetryConfig.custom()

                .maxAttempts(maxAttempts)

                .waitDuration(waitDuration)

                .retryOnException(
                        this::isRetryableException
                )

                .build();

        Retry retry = Retry.of(
                "inventoryReservation",
                config
        );

        retry.getEventPublisher().onRetry(event ->

                log.warn(
                        "Inventory reservation retry attempt: {}. Cause: {}",
                        event.getNumberOfRetryAttempts(),
                        event.getLastThrowable().toString()
                )
        );

        return retry;
    }

    private boolean isRetryableException(
            Throwable exception) {

        if (exception instanceof ResourceAccessException) {

            return hasCause(exception, ConnectException.class)
                    || hasCause(exception, HttpConnectTimeoutException.class);
        }

        if (exception instanceof HttpServerErrorException serverError) {

            int status = serverError.getStatusCode().value();

            return status == 502 || status == 503;
        }

        return false;
    }

    private boolean hasCause(
            Throwable exception,
            Class<? extends Throwable> expectedType) {

        Throwable current = exception;

        while (current != null) {

            if (expectedType.isInstance(current)) {
                return true;
            }

            current = current.getCause();
        }

        return false;
    }
}
