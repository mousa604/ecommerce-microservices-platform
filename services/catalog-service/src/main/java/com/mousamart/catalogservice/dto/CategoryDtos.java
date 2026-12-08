package com.mousamart.catalogservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class CategoryDtos {

    private CategoryDtos() {
    }

    public record CreateRequest(

            @NotBlank
            @Size(max = 150)
            String name,

            @Size(max = 500)
            String description,

            Long parentId

    ) {
    }

    public record UpdateRequest(

            @NotBlank
            @Size(max = 150)
            String name,

            @Size(max = 500)
            String description,

            Long parentId

    ) {
    }

    public record Response(
            Long id,
            String name,
            String slug,
            String description,
            Long parentId,
            Boolean active
    ) {
    }
}