package com.mousamart.catalogservice.controller;

import com.mousamart.catalogservice.dto.ProductDtos.*;
import com.mousamart.catalogservice.service.ProductService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<Page<Response>> search(

            @RequestParam(required = false)
            String keyword,

            @RequestParam(required = false)
            Long categoryId,

            @RequestParam(required = false)
            BigDecimal minPrice,

            @RequestParam(required = false)
            BigDecimal maxPrice,

            @PageableDefault(
                    size = 20,
                    sort = "createdAt"
            )
            Pageable pageable) {

        return ResponseEntity.ok(
                productService.search(
                        keyword,
                        categoryId,
                        minPrice,
                        maxPrice,
                        pageable
                )
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<Response> getById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                productService.getPublishedById(id)
        );
    }

    @PostMapping
    public ResponseEntity<Response> create(

            @AuthenticationPrincipal Jwt jwt,

            @Valid @RequestBody CreateRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        productService.create(
                                request,
                                jwt.getTokenValue()
                        )
                );
    }

    @PutMapping("/{id}")
    public ResponseEntity<Response> update(

            @PathVariable Long id,

            @AuthenticationPrincipal Jwt jwt,

            @Valid @RequestBody UpdateRequest request) {

        boolean isAdmin = jwt.getClaimAsStringList("roles") != null
                && jwt.getClaimAsStringList("roles").contains("ADMIN");

        return ResponseEntity.ok(
                productService.update(
                        id,
                        request,
                        jwt.getTokenValue(),
                        isAdmin
                )
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(

            @PathVariable Long id,

            @AuthenticationPrincipal Jwt jwt) {

        boolean isAdmin = jwt.getClaimAsStringList("roles") != null
                && jwt.getClaimAsStringList("roles").contains("ADMIN");

        productService.delete(
                id,
                jwt.getTokenValue(),
                isAdmin
        );

        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Response> changeStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusRequest request) {

        return ResponseEntity.ok(
                productService.changeStatus(
                        id,
                        request.status()
                )
        );
    }


}