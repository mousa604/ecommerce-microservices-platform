package com.mousamart.sellerservice.service;

import com.mousamart.sellerservice.client.IdentityClient;
import com.mousamart.sellerservice.dto.SellerDtos.*;
import com.mousamart.sellerservice.entity.Seller;
import com.mousamart.sellerservice.entity.SellerStatus;
import com.mousamart.sellerservice.repository.SellerRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SellerService {

    private final SellerRepository sellerRepository;

    private final IdentityClient identityClient;
    public SellerService(SellerRepository sellerRepository, IdentityClient identityClient) {
        this.sellerRepository = sellerRepository;
        this.identityClient = identityClient;
    }

    // =========================
    // APPLY AS SELLER
    // =========================

    @Transactional
    public SellerResponse apply(
            Long accountId,
            ApplicationRequest request) {

        if (sellerRepository.existsByAccountId(accountId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Seller application already exists"
            );
        }

        Seller seller = new Seller(
                accountId,
                request.storeName(),
                request.description(),
                request.contactEmail(),
                request.phone()
        );

        Seller savedSeller = sellerRepository.save(seller);

        return mapToResponse(savedSeller);
    }

    // =========================
    // GET MY STORE
    // =========================

    @Transactional(readOnly = true)
    public SellerResponse getMyStore(Long accountId) {

        Seller seller = getSellerByAccountId(accountId);

        return mapToResponse(seller);
    }

    // =========================
    // UPDATE MY STORE
    // =========================

    @Transactional
    public SellerResponse updateMyStore(
            Long accountId,
            UpdateStoreRequest request) {

        Seller seller = getSellerByAccountId(accountId);

        if (seller.getStatus() == SellerStatus.SUSPENDED) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Suspended seller cannot update store"
            );
        }

        seller.updateStore(
                request.storeName(),
                request.description(),
                request.contactEmail(),
                request.phone()
        );

        return mapToResponse(sellerRepository.save(seller));
    }

    // =========================
    // GET PUBLIC STORE
    // =========================

    @Transactional(readOnly = true)
    public SellerResponse getPublicStore(Long sellerId) {

        Seller seller = sellerRepository
                .findByIdAndStatus(
                        sellerId,
                        SellerStatus.APPROVED
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Store not found"
                        )
                );

        return mapToResponse(seller);
    }

    // =========================
    // ADMIN: GET SELLERS
    // =========================

    @Transactional(readOnly = true)
    public Page<SellerResponse> getSellers(
            SellerStatus status,
            Pageable pageable) {

        Page<Seller> sellers;

        if (status == null) {
            sellers = sellerRepository
                    .findAllByOrderByCreatedAtDesc(pageable);
        } else {
            sellers = sellerRepository
                    .findByStatus(status, pageable);
        }

        return sellers.map(this::mapToResponse);
    }

    // =========================
    // ADMIN: CHANGE STATUS
    // =========================


    @Transactional
    public SellerResponse changeStatus(
            Long sellerId,
            StatusRequest request) {

        Seller seller = sellerRepository.findById(sellerId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Seller not found"
                        )
                );

        SellerStatus newStatus = request.status();

        if (newStatus == SellerStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot change seller status to PENDING"
            );
        }

        if (newStatus == SellerStatus.REJECTED &&
                (request.rejectionReason() == null ||
                        request.rejectionReason().isBlank())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Rejection reason is required"
            );
        }

        // Grant SELLER role before approving the seller.
        if (newStatus == SellerStatus.APPROVED) {
            try {
                identityClient.grantSellerRole(seller.getAccountId());

            } catch (RestClientException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Could not grant SELLER role through Identity Service",
                        exception
                );
            }
        }

        seller.changeStatus(
                newStatus,
                newStatus == SellerStatus.REJECTED
                        ? request.rejectionReason()
                        : null
        );

        return mapToResponse(sellerRepository.save(seller));
    }


    // =========================
    // HELPERS
    // =========================

    private Seller getSellerByAccountId(Long accountId) {

        return sellerRepository.findByAccountId(accountId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Seller application not found"
                        )
                );
    }

    private SellerResponse mapToResponse(Seller seller) {

        return new SellerResponse(
                seller.getId(),
                seller.getStoreName(),
                seller.getDescription(),
                seller.getContactEmail(),
                seller.getPhone(),
                seller.getStatus(),
                seller.getRejectionReason(),
                seller.getCreatedAt()
        );
    }
}