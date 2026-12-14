package com.mousamart.userservice.service;

import com.mousamart.userservice.dto.UserDtos.*;
import com.mousamart.userservice.entity.UserAddress;
import com.mousamart.userservice.entity.UserProfile;
import com.mousamart.userservice.repository.UserAddressRepository;
import com.mousamart.userservice.repository.UserProfileRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class UserService {

    private final UserProfileRepository profileRepository;
    private final UserAddressRepository addressRepository;

    public UserService(
            UserProfileRepository profileRepository,
            UserAddressRepository addressRepository) {

        this.profileRepository = profileRepository;
        this.addressRepository = addressRepository;
    }

    // =========================
    // GET MY PROFILE
    // =========================

    @Transactional(readOnly = true)
    public ProfileResponse getMyProfile(Long accountId) {

        UserProfile profile = getProfileByAccountId(accountId);

        return mapProfileToResponse(profile);
    }

    // =========================
    // CREATE OR UPDATE PROFILE
    // =========================

    @Transactional
    public ProfileResponse saveMyProfile(
            Long accountId,
            ProfileRequest request) {

        UserProfile profile = profileRepository
                .findByAccountId(accountId)
                .orElseGet(() -> new UserProfile(
                        accountId,
                        request.firstName(),
                        request.lastName(),
                        request.phone()
                ));

        profile.updateProfile(
                request.firstName(),
                request.lastName(),
                request.phone()
        );

        UserProfile savedProfile =
                profileRepository.save(profile);

        return mapProfileToResponse(savedProfile);
    }

    // =========================
    // ADD ADDRESS
    // =========================

    @Transactional
    public AddressResponse addAddress(
            Long accountId,
            AddressRequest request) {

        UserProfile profile = getProfileByAccountId(accountId);

        if (request.defaultAddress()) {
            clearDefaultAddresses(profile.getId());
        }

        UserAddress address = new UserAddress(
                profile,
                request.label(),
                request.recipientName(),
                request.phone(),
                request.addressLine1(),
                request.addressLine2(),
                request.city(),
                request.state(),
                request.postalCode(),
                request.country(),
                request.defaultAddress()
        );

        UserAddress savedAddress =
                addressRepository.save(address);

        return mapAddressToResponse(savedAddress);
    }

    // =========================
    // GET MY ADDRESSES
    // =========================

    @Transactional(readOnly = true)
    public List<AddressResponse> getMyAddresses(Long accountId) {

        UserProfile profile = getProfileByAccountId(accountId);

        return addressRepository
                .findByProfile_IdOrderByCreatedAtDesc(profile.getId())
                .stream()
                .map(this::mapAddressToResponse)
                .toList();
    }

    // =========================
    // UPDATE ADDRESS
    // =========================

    @Transactional
    public AddressResponse updateAddress(
            Long accountId,
            Long addressId,
            AddressRequest request) {

        UserProfile profile = getProfileByAccountId(accountId);

        UserAddress address = getOwnedAddress(
                profile.getId(),
                addressId
        );

        if (request.defaultAddress()) {
            clearDefaultAddresses(profile.getId());
        }

        address.updateAddress(
                request.label(),
                request.recipientName(),
                request.phone(),
                request.addressLine1(),
                request.addressLine2(),
                request.city(),
                request.state(),
                request.postalCode(),
                request.country()
        );

        address.setDefaultAddress(request.defaultAddress());

        return mapAddressToResponse(
                addressRepository.save(address)
        );
    }

    // =========================
    // SET DEFAULT ADDRESS
    // =========================

    @Transactional
    public AddressResponse setDefaultAddress(
            Long accountId,
            Long addressId) {

        UserProfile profile = getProfileByAccountId(accountId);

        UserAddress address = getOwnedAddress(
                profile.getId(),
                addressId
        );

        clearDefaultAddresses(profile.getId());

        address.setDefaultAddress(true);

        return mapAddressToResponse(
                addressRepository.save(address)
        );
    }

    // =========================
    // DELETE ADDRESS
    // =========================

    @Transactional
    public MessageResponse deleteAddress(
            Long accountId,
            Long addressId) {

        UserProfile profile = getProfileByAccountId(accountId);

        UserAddress address = getOwnedAddress(
                profile.getId(),
                addressId
        );

        addressRepository.delete(address);

        return new MessageResponse(
                "Address deleted successfully"
        );
    }

    // =========================
    // HELPERS
    // =========================

    private UserProfile getProfileByAccountId(Long accountId) {

        return profileRepository.findByAccountId(accountId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User profile not found"
                        )
                );
    }

    private UserAddress getOwnedAddress(
            Long profileId,
            Long addressId) {

        return addressRepository
                .findByProfile_IdAndId(profileId, addressId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Address not found"
                        )
                );
    }

    private void clearDefaultAddresses(Long profileId) {

        List<UserAddress> addresses =
                addressRepository.findByProfile_IdOrderByCreatedAtDesc(
                        profileId
                );

        addresses.forEach(address ->
                address.setDefaultAddress(false)
        );
    }

    private ProfileResponse mapProfileToResponse(
            UserProfile profile) {

        return new ProfileResponse(
                profile.getId(),
                profile.getAccountId(),
                profile.getFirstName(),
                profile.getLastName(),
                profile.getPhone(),
                profile.getCreatedAt()
        );
    }

    private AddressResponse mapAddressToResponse(
            UserAddress address) {

        return new AddressResponse(
                address.getId(),
                address.getLabel(),
                address.getRecipientName(),
                address.getPhone(),
                address.getAddressLine1(),
                address.getAddressLine2(),
                address.getCity(),
                address.getState(),
                address.getPostalCode(),
                address.getCountry(),
                address.isDefaultAddress(),
                address.getCreatedAt()
        );
    }
}