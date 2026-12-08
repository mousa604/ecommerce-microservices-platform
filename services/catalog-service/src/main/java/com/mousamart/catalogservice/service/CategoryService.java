package com.mousamart.catalogservice.service;

import com.mousamart.catalogservice.dto.CategoryDtos.*;
import com.mousamart.catalogservice.entity.Category;
import com.mousamart.catalogservice.repository.CategoryRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<Response> getAllActive() {

        return categoryRepository.findAllByActiveTrue()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Response getById(Long id) {

        Category category = categoryRepository
                .findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Category not found"
                ));

        return toResponse(category);
    }

    @Transactional
    public Response create(CreateRequest request) {

        String slug = generateSlug(request.name());

        if (categoryRepository.existsBySlug(slug)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Category slug already exists"
            );
        }

        Category parent = getParent(request.parentId());

        Category category = new Category(
                request.name().trim(),
                slug,
                request.description(),
                parent
        );

        return toResponse(categoryRepository.save(category));
    }

    @Transactional
    public Response update(Long id, UpdateRequest request) {

        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Category not found"
                ));

        String slug = generateSlug(request.name());

        if (categoryRepository.existsBySlugAndIdNot(slug, id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Category slug already exists"
            );
        }

        Category parent = getParent(request.parentId());

        if (parent != null && parent.getId().equals(id)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Category cannot be its own parent"
            );
        }

        category.update(
                request.name().trim(),
                slug,
                request.description(),
                parent
        );

        return toResponse(category);
    }

    @Transactional
    public void changeActiveStatus(Long id, boolean active) {

        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Category not found"
                ));

        category.setActive(active);
    }

    private Category getParent(Long parentId) {

        if (parentId == null) {
            return null;
        }

        return categoryRepository.findById(parentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Parent category not found"
                ));
    }

    private Response toResponse(Category category) {

        return new Response(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getDescription(),
                category.getParent() == null
                        ? null
                        : category.getParent().getId(),
                category.getActive()
        );
    }

    private String generateSlug(String value) {

        String normalized = Normalizer
                .normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");

        return normalized
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }
}