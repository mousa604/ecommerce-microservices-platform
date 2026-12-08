package com.mousamart.identityservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(

            @NotBlank
            @Email
            String email,

            @NotBlank
            @Size(min = 8, max = 100)
            String password

    ) {
    }

    public record LoginRequest(

            @NotBlank
            @Email
            String email,

            @NotBlank
            String password

    ) {
    }

    public record RefreshRequest(

            @NotBlank
            String refreshToken

    ) {
    }

    public record LogoutRequest(

            @NotBlank
            String refreshToken

    ) {
    }

    public record AuthResponse(

            Long accountId,
            String email,
            List<String> roles,
            String accessToken,
            String refreshToken,
            String tokenType,
            long expiresIn

    ) {
    }

    public record MessageResponse(String message) {
    }
}