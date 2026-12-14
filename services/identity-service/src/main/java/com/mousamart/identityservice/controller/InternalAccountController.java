
package com.mousamart.identityservice.controller;

import com.mousamart.identityservice.dto.AuthDtos.MessageResponse;
import com.mousamart.identityservice.service.AuthService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@RestController
@RequestMapping("/internal/v1/accounts")
public class InternalAccountController {

    private final AuthService authService;
    private final String internalServiceKey;

    public InternalAccountController(
            AuthService authService,
            @Value("${app.security.internal-service-key}")
            String internalServiceKey) {

        this.authService = authService;
        this.internalServiceKey = internalServiceKey;
    }

    @PostMapping("/{accountId}/roles/seller")
    public MessageResponse grantSellerRole(
            @PathVariable Long accountId,
            @RequestHeader(
                    value = "X-Internal-Service-Key",
                    required = false
            )
            String providedKey) {

        if (!isValidInternalKey(providedKey)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Invalid internal service key"
            );
        }

        return authService.grantSellerRole(accountId);
    }

    private boolean isValidInternalKey(String providedKey) {

        if (providedKey == null || internalServiceKey == null) {
            return false;
        }

        return MessageDigest.isEqual(
                internalServiceKey.getBytes(StandardCharsets.UTF_8),
                providedKey.getBytes(StandardCharsets.UTF_8)
        );
    }
}
