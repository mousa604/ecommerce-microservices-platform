package com.mousamart.catalogservice.service;

import com.mousamart.catalogservice.dto.ProductDtos.*;
import com.mousamart.catalogservice.entity.*;
import com.mousamart.catalogservice.repository.CategoryRepository;
import com.mousamart.catalogservice.repository.ProductRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository) {

        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    // =========================
    // PUBLIC SEARCH
    // =========================

    @Transactional(readOnly = true)
    public Page<Response> search(
            String keyword,
            Long categoryId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable) {

        if (minPrice != null && maxPrice != null
                && minPrice.compareTo(maxPrice) > 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Minimum price cannot exceed maximum price"
            );
        }

        String normalizedKeyword =
                keyword == null || keyword.isBlank()
                        ? null
                        : keyword.trim();

        return productRepository.searchPublishedProducts(
                        normalizedKeyword,
                        categoryId,
                        minPrice,
                        maxPrice,
                        ProductStatus.ACTIVE,
                        pageable
                )
                .map(this::toResponse);
    }

    // =========================
    // PUBLIC PRODUCT DETAILS
    // =========================

    @Transactional(readOnly = true)
    public Response getPublishedById(Long id) {

        Product product = productRepository
                .findByIdAndStatus(id, ProductStatus.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        if (!Boolean.TRUE.equals(product.getCategory().getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found"
            );
        }

        return toResponse(product);
    }

    // =========================
    // CREATE PRODUCT
    // =========================

    @Transactional
    public Response create(CreateRequest request) {

        Category category = getActiveCategory(request.categoryId());

        if (productRepository.existsBySellerIdAndSku(
                request.sellerId(),
                request.sku())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "SKU already exists for this seller"
            );
        }

        String slug = generateSlug(request.name());

        if (productRepository.existsBySlug(slug)) {
            slug = slug + "-" + System.nanoTime();
        }

        Product product = new Product(
                request.sellerId(),
                category,
                request.name().trim(),
                slug,
                request.sku().trim(),
                request.description(),
                request.price(),
                request.currency()
        );

        addImages(product, request.images());

        Product savedProduct = productRepository.save(product);

        return toResponse(savedProduct);
    }

    // =========================
    // UPDATE PRODUCT
    // =========================

    @Transactional
    public Response update(Long id, UpdateRequest request) {

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        Category category = getActiveCategory(request.categoryId());

        String slug = generateSlug(request.name());

        if (productRepository.existsBySlugAndIdNot(slug, id)) {
            slug = slug + "-" + product.getId();
        }

        product.updateDetails(
                category,
                request.name().trim(),
                slug,
                request.description(),
                request.price(),
                request.currency()
        );

        product.clearImages();

        addImages(product, request.images());

        return toResponse(product);
    }

    // =========================
    // CHANGE STATUS
    // =========================

    @Transactional
    public Response changeStatus(
            Long id,
            ProductStatus newStatus) {

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        if (newStatus == ProductStatus.ACTIVE
                && !Boolean.TRUE.equals(product.getCategory().getActive())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot publish a product under an inactive category"
            );
        }

        product.changeStatus(newStatus);

        return toResponse(product);
    }

    // =========================
    // HELPERS
    // =========================

    private Category getActiveCategory(Long categoryId) {

        return categoryRepository.findByIdAndActiveTrue(categoryId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Category does not exist or is inactive"
                ));
    }

    private void addImages(
            Product product,
            List<ImageRequest> imageRequests) {

        if (imageRequests == null || imageRequests.isEmpty()) {
            return;
        }

        long primaryCount = imageRequests.stream()
                .filter(image -> Boolean.TRUE.equals(image.primary()))
                .count();

        if (primaryCount > 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A product can have only one primary image"
            );
        }

        for (int i = 0; i < imageRequests.size(); i++) {

            ImageRequest request = imageRequests.get(i);

            boolean isPrimary;

            if (primaryCount == 0) {
                isPrimary = i == 0;
            } else {
                isPrimary = Boolean.TRUE.equals(request.primary());
            }

            int displayOrder = request.displayOrder() == null
                    ? i
                    : request.displayOrder();

            ProductImage image = new ProductImage(
                    request.imageUrl().trim(),
                    isPrimary,
                    displayOrder
            );

            product.addImage(image);
        }
    }

    private Response toResponse(Product product) {

        List<ImageResponse> images = product.getImages()
                .stream()
                .map(image -> new ImageResponse(
                        image.getId(),
                        image.getImageUrl(),
                        image.getPrimary(),
                        image.getDisplayOrder()
                ))
                .toList();

        return new Response(
                product.getId(),
                product.getSellerId(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getName(),
                product.getSlug(),
                product.getSku(),
                product.getDescription(),
                product.getPrice(),
                product.getCurrency(),
                product.getStatus(),
                images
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