package com.mousamart.catalogservice.controller;

import com.mousamart.catalogservice.dto.ProductDtos.*;
import com.mousamart.catalogservice.service.ProductService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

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
            @Valid @RequestBody CreateRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(productService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Response> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRequest request) {

        return ResponseEntity.ok(
                productService.update(id, request)
        );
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