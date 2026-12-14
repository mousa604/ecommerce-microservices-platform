package com.mousamart.sellerservice.repository;

import com.mousamart.sellerservice.entity.Seller;
import com.mousamart.sellerservice.entity.SellerStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SellerRepository
        extends JpaRepository<Seller, Long> {

    Optional<Seller> findByAccountId(Long accountId);

    boolean existsByAccountId(Long accountId);

    Page<Seller> findByStatus(
            SellerStatus status,
            Pageable pageable
    );

    Page<Seller> findAllByOrderByCreatedAtDesc(
            Pageable pageable
    );

    Optional<Seller> findByIdAndStatus(
            Long id,
            SellerStatus status
    );
}