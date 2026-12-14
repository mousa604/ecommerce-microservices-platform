package com.mousamart.catalogservice.service;

import com.mousamart.catalogservice.client.SellerClient;
import com.mousamart.catalogservice.dto.ProductDtos.*;
import com.mousamart.catalogservice.entity.*;
import com.mousamart.catalogservice.repository.CategoryRepository;
import com.mousamart.catalogservice.repository.ProductRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SellerClient sellerClient;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository, SellerClient sellerClient) {

        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.sellerClient = sellerClient;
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
    public Response create(
            CreateRequest request,
            String accessToken) {

        // 1. Get the approved seller from Seller Service.
        SellerClient.SellerProfile sellerProfile;

        try {

            sellerProfile = sellerClient.getCurrentSeller(accessToken);

        } catch (HttpClientErrorException.NotFound exception) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Seller profile not found",
                    exception
            );

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Could not communicate with Seller Service",
                    exception
            );
        }

        // 2. Validate seller response.
        if (sellerProfile == null || sellerProfile.id() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Invalid response from Seller Service"
            );
        }

        // 3. Only approved sellers can create products.
        if (!"APPROVED".equalsIgnoreCase(sellerProfile.status())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only approved sellers can create products"
            );
        }

        // 4. Get seller ID from Seller Service.
        Long sellerId = sellerProfile.id();

        // 5. Validate category.
        Category category = getActiveCategory(request.categoryId());

        // 6. Check SKU uniqueness for this seller.
        if (productRepository.existsBySellerIdAndSku(
                sellerId,
                request.sku())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "SKU already exists for this seller"
            );
        }

        // 7. Generate product slug.
        String slug = generateSlug(request.name());

        if (productRepository.existsBySlug(slug)) {
            slug = slug + "-" + System.nanoTime();
        }

        // 8. Create product using trusted seller ID.
        Product product = new Product(
                sellerId,
                category,
                request.name().trim(),
                slug,
                request.sku().trim(),
                request.description(),
                request.price(),
                request.currency()
        );

        // 9. Add product images.
        addImages(product, request.images());

        // 10. Save product.
        Product savedProduct = productRepository.save(product);

        return toResponse(savedProduct);
    }

    // =========================
    // UPDATE PRODUCT
    // =========================


    @Transactional
    public Response update(
            Long id,
            UpdateRequest request,
            String accessToken,
            boolean isAdmin) {

        Product product;

        // 1. ADMIN can update any product.
        if (isAdmin) {

            product = productRepository.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Product not found"
                    ));

        } else {

            // 2. Get current seller from Seller Service.
            SellerClient.SellerProfile sellerProfile;

            try {

                sellerProfile = sellerClient.getCurrentSeller(accessToken);

            } catch (HttpClientErrorException.NotFound exception) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Seller profile not found",
                        exception
                );

            } catch (RestClientException exception) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Could not communicate with Seller Service",
                        exception
                );
            }

            // 3. Validate seller response.
            if (sellerProfile == null || sellerProfile.id() == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Invalid response from Seller Service"
                );
            }

            // 4. Only approved sellers can update products.
            if (!"APPROVED".equalsIgnoreCase(sellerProfile.status())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only approved sellers can update products"
                );
            }

            // 5. Find product owned by current seller.
            product = productRepository.findByIdAndSellerId(
                            id,
                            sellerProfile.id()
                    )
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Product not found"
                    ));
        }

        // 6. Validate category.
        Category category = getActiveCategory(request.categoryId());

        // 7. Generate new slug.
        String slug = generateSlug(request.name());

        if (productRepository.existsBySlugAndIdNot(slug, id)) {
            slug = slug + "-" + product.getId();
        }

        // 8. Update product details.
        product.updateDetails(
                category,
                request.name().trim(),
                slug,
                request.description(),
                request.price(),
                request.currency()
        );

        // 9. Replace product images.
        product.clearImages();
        productRepository.flush();

        addImages(product, request.images());

        return toResponse(product);
    }

    @Transactional
    public void delete(
            Long id,
            String accessToken,
            boolean isAdmin) {

        Product product;

        // 1. ADMIN can delete any product.
        if (isAdmin) {

            product = productRepository.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Product not found"
                    ));

        } else {

            // 2. Get current seller from Seller Service.
            SellerClient.SellerProfile sellerProfile;

            try {

                sellerProfile = sellerClient.getCurrentSeller(accessToken);

            } catch (HttpClientErrorException.NotFound exception) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Seller profile not found",
                        exception
                );

            } catch (RestClientException exception) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Could not communicate with Seller Service",
                        exception
                );
            }

            // 3. Validate seller response.
            if (sellerProfile == null || sellerProfile.id() == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Invalid response from Seller Service"
                );
            }

            // 4. Only approved sellers can delete products.
            if (!"APPROVED".equalsIgnoreCase(sellerProfile.status())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only approved sellers can delete products"
                );
            }

            // 5. Find product owned by current seller.
            product = productRepository.findByIdAndSellerId(
                            id,
                            sellerProfile.id()
                    )
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Product not found"
                    ));
        }

        // 6. Delete product.
        productRepository.delete(product);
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