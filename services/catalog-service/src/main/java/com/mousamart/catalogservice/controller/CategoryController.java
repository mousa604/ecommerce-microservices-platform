package com.mousamart.catalogservice.controller;

import com.mousamart.catalogservice.dto.CategoryDtos.*;
import com.mousamart.catalogservice.service.CategoryService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ResponseEntity<List<Response>> getAll() {
        return ResponseEntity.ok(categoryService.getAllActive());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Response> getById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                categoryService.getById(id)
        );
    }

    @PostMapping
    public ResponseEntity<Response> create(
            @Valid @RequestBody CreateRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(categoryService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Response> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRequest request) {

        return ResponseEntity.ok(
                categoryService.update(id, request)
        );
    }

    @PatchMapping("/{id}/activation")
    public ResponseEntity<Map<String, String>> changeActivation(
            @PathVariable Long id,
            @RequestParam boolean active) {

        categoryService.changeActiveStatus(id, active);

        return ResponseEntity.ok(
                Map.of("message", "Category status updated")
        );
    }
}