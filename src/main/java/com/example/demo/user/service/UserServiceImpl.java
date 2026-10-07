package com.example.demo.user.service;

import com.example.demo.user.converter.AddressConverter;
import com.example.demo.user.converter.RoleConverter;
import com.example.demo.user.converter.UserConverter;
import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.dto.response.UserProfileResponse;
import com.example.demo.user.entity.Address;
import com.example.demo.user.entity.User;
import com.example.demo.engagement.service.EngagementStatisticsService;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.service.ShopService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.repository.AddressRepository;
import com.example.demo.user.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import com.example.demo.user.repository.RoleRepository;
import com.example.demo.user.entity.Role;

@Service
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final RoleRepository roleRepository;
    private final ShopService shopService;
    private final EngagementStatisticsService engagementStatisticsService;
    private final UserConverter userConverter;
    private final AddressConverter addressConverter;
    private final RoleConverter roleConverter;

    public UserServiceImpl(
            UserRepository userRepository,
            AddressRepository addressRepository,
            UserConverter userConverter,
            AddressConverter addressConverter,
            RoleRepository roleRepository,
            RoleConverter roleConverter,
            ShopService shopService,
            EngagementStatisticsService engagementStatisticsService) {
        this.userRepository = userRepository;
        this.addressRepository = addressRepository;
        this.userConverter = userConverter;
        this.addressConverter = addressConverter;
        this.roleRepository = roleRepository;
        this.roleConverter = roleConverter;
        this.shopService = shopService;
        this.engagementStatisticsService = engagementStatisticsService;
    }

    @Override
    public UserResponse getUser(Long userId) {
        User user = getRequiredUser(userId);
        return userConverter.toResponse(user);
    }

    @Override
    public UserProfileResponse getUserProfile(Long userId) {
        User user = getRequiredUser(userId);
        long followingCount = engagementStatisticsService.getActiveShopFollowingCount(userId);
        Shop shop = shopService.findOwnedShop(userId).orElse(null);
        long followerCount = shop == null ? 0 : engagementStatisticsService.getShopFollowerCount(shop.getId());
        Double rating = shop == null ? null : engagementStatisticsService.getShopRating(shop.getId());
        return userConverter.toProfileResponse(
                user,
                followingCount,
                followerCount,
                rating == null ? 0.0 : rating
        );
    }

    @Override
    public UserResponse updateUser(Long userId, UserRequest userRequest) {
        User existingUser = getRequiredUser(userId);
        validateUniqueUserFields(userRequest, userId);
        userConverter.updateEntity(userRequest, existingUser);
        User updatedUser = userRepository.save(existingUser);
        return userConverter.toResponse(updatedUser);
    }

    @Override
    public void deleteUser(Long userId) {
        User existingUser = getRequiredUser(userId);
        userRepository.delete(existingUser);
    }

    @Override
    public List<RoleResponse> getUserRoles(Long userId) {
        getRequiredUser(userId);
        List<Role> roles = roleRepository.findByUsersId(userId);
        return roleConverter.toResponseList(roles);
    }

    @Override
    public AddressResponse createAddress(Long userId, AddressRequest addressRequest) {
        User user = getRequiredUser(userId);
        clearOtherDefaultAddresses(userId, null, addressRequest.getIsDefault());
        Address address = addressConverter.toEntity(addressRequest);
        address.setUser(user);
        Address savedAddress = addressRepository.save(address);
        return addressConverter.toResponse(savedAddress);
    }

    @Override
    public List<AddressResponse> getAddresses(Long userId) {
        getRequiredUser(userId);
        List<Address> addresses = addressRepository.findByUserId(userId);
        return addresses.stream().map(addressConverter::toResponse).toList();
    }

    @Override
    public AddressResponse getAddress(Long userId, Long addressId) {
        Address address = addressRepository.findByUserIdAndId(userId, addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
        return addressConverter.toResponse(address);
    }

    @Override
    public AddressResponse updateAddress(Long userId, Long addressId, AddressRequest addressRequest) {
        Address address = addressRepository.findByUserIdAndId(userId, addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
        clearOtherDefaultAddresses(userId, addressId, addressRequest.getIsDefault());
        addressConverter.updateEntity(addressRequest, address);
        address = addressRepository.save(address);
        return addressConverter.toResponse(address);
    }

    @Override
    public void deleteAddress(Long userId, Long addressId) {
        Address address = addressRepository.findByUserIdAndId(userId, addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
        addressRepository.delete(address);
    }

    private User getRequiredUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void validateUniqueUserFields(UserRequest userRequest, Long userId) {
        boolean usernameExists = userRequest.getUsername() != null
                && (userId == null
                ? userRepository.existsByUsername(userRequest.getUsername())
                : userRepository.existsByUsernameAndIdNot(userRequest.getUsername(), userId));
        if (usernameExists) {
            throw new IllegalStateException("Username already exists");
        }

        boolean emailExists = userRequest.getEmail() != null
                && (userId == null
                ? userRepository.existsByEmail(userRequest.getEmail())
                : userRepository.existsByEmailAndIdNot(userRequest.getEmail(), userId));
        if (emailExists) {
            throw new IllegalStateException("Email already exists");
        }
    }

    private void clearOtherDefaultAddresses(Long userId, Long currentAddressId, Boolean makeDefault) {
        if (!Boolean.TRUE.equals(makeDefault)) {
            return;
        }
        addressRepository.findByUserIdAndIsDefaultTrue(userId).stream()
                .filter(address -> currentAddressId == null || !address.getId().equals(currentAddressId))
                .forEach(address -> address.setIsDefault(false));
    }
}
