package com.mousamart.sellerservice.dto;

import com.mousamart.sellerservice.entity.SellerStatus;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;

public final class SellerDtos {

    private SellerDtos() {
    }

    public record ApplicationRequest(

            @NotBlank
            @Size(max = 150)
            String storeName,

            @Size(max = 2000)
            String description,

            @NotBlank
            @Email
            String contactEmail,

            @NotBlank
            @Size(max = 30)
            String phone

    ) {
    }

    public record UpdateStoreRequest(

            @NotBlank
            @Size(max = 150)
            String storeName,

            @Size(max = 2000)
            String description,

            @NotBlank
            @Email
            String contactEmail,

            @NotBlank
            @Size(max = 30)
            String phone

    ) {
    }

    public record StatusRequest(

            @NotNull
            SellerStatus status,

            @Size(max = 1000)
            String rejectionReason

    ) {
    }

    public record SellerResponse(

            Long id,
            String storeName,
            String description,
            String contactEmail,
            String phone,
            SellerStatus status,
            String rejectionReason,
            LocalDateTime createdAt

    ) {
    }

}