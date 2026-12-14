package com.mousamart.userservice.repository;

import com.mousamart.userservice.entity.UserAddress;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAddressRepository
        extends JpaRepository<UserAddress, Long> {

    List<UserAddress> findByProfile_IdOrderByCreatedAtDesc(
            Long profileId
    );

    Optional<UserAddress> findByProfile_IdAndId(
            Long profileId,
            Long addressId
    );
}
