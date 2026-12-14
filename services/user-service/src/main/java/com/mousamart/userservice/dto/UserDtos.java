package com.mousamart.userservice.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;

public final class UserDtos {

    private UserDtos() {
    }

    public record ProfileRequest(

            @NotBlank
            @Size(max = 100)
            String firstName,

            @NotBlank
            @Size(max = 100)
            String lastName,

            @NotBlank
            @Size(max = 30)
            String phone

    ) {
    }

    public record ProfileResponse(

            Long id,
            Long accountId,
            String firstName,
            String lastName,
            String phone,
            LocalDateTime createdAt

    ) {
    }

    public record AddressRequest(

            @NotBlank
            @Size(max = 50)
            String label,

            @NotBlank
            @Size(max = 150)
            String recipientName,

            @NotBlank
            @Size(max = 30)
            String phone,

            @NotBlank
            @Size(max = 255)
            String addressLine1,

            @Size(max = 255)
            String addressLine2,

            @NotBlank
            @Size(max = 100)
            String city,

            @Size(max = 100)
            String state,

            @Size(max = 30)
            String postalCode,

            @NotBlank
            @Size(max = 100)
            String country,

            boolean defaultAddress

    ) {
    }

    public record AddressResponse(

            Long id,
            String label,
            String recipientName,
            String phone,
            String addressLine1,
            String addressLine2,
            String city,
            String state,
            String postalCode,
            String country,
            boolean defaultAddress,
            LocalDateTime createdAt

    ) {
    }

    public record MessageResponse(String message) {
    }
}