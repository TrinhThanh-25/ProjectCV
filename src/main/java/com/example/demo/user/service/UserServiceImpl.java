package com.example.demo.user.service;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.service.ReviewStatisticsService;
import com.example.demo.engagement.service.UserShopFollowStatisticsService;
import com.example.demo.media.service.ImageReferenceService;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.service.ShopService;
import com.example.demo.user.converter.UserConverter;
import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.dto.response.UserProfileResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.repository.UserRepository;
import com.example.demo.user.validator.UserValidator;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserServiceImpl implements UserService {

    @PersistenceContext
    private EntityManager entityManager;

    private final UserValidator userValidator;
    private final UserRepository userRepository;
    private final UserConverter userConverter;
    private final ShopService shopService;
    private final UserShopFollowStatisticsService followStatisticsService;
    private final ReviewStatisticsService reviewStatisticsService;
    private final PasswordEncoder passwordEncoder;
    private final RoleService roleService;
    private final ImageReferenceService imageReferenceService;

    public UserServiceImpl(
        UserRepository userRepository,
        UserConverter userConverter,
        ShopService shopService,
        UserShopFollowStatisticsService followStatisticsService,
        ReviewStatisticsService reviewStatisticsService,
        PasswordEncoder passwordEncoder,
        RoleService roleService,
        UserValidator userValidator,
        ImageReferenceService imageReferenceService
    ) {
        this.userValidator = userValidator;
        this.userRepository = userRepository;
        this.userConverter = userConverter;
        this.shopService = shopService;
        this.followStatisticsService = followStatisticsService;
        this.reviewStatisticsService = reviewStatisticsService;
        this.passwordEncoder = passwordEncoder;
        this.roleService = roleService;
        this.imageReferenceService = imageReferenceService;
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUser(Long userId) {
        User user = getUserEntity(userId);
        return userConverter.toResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileResponse getUserProfile(Long userId) {
        User user = getUserEntity(userId);
        long followingCount = followStatisticsService.getActiveShopFollowingCount(userId);
        Shop shop = shopService.getOwnedShopEntity(userId).orElse(null);
        long followerCount =
            shop == null ? 0 : followStatisticsService.getShopFollowerCount(shop.getId());
        Double rating = shop == null ? null : reviewStatisticsService.getShopRating(shop.getId());
        return userConverter.toProfileResponse(
            user,
            followingCount,
            followerCount,
            rating == null ? 0.0 : rating
        );
    }

    @Override
    @Transactional(readOnly = true)
    public User getUserEntity(Long userId) {
        return userRepository
            .findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Override
    @Transactional
    public User getUserEntityForUpdate(Long userId) {
        User user = userRepository
            .findForUpdateById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        // The repository holds the lock; refresh an instance that may already be managed.
        entityManager.refresh(user);
        return user;
    }

    @Override
    @Transactional
    public UserResponse updateUser(Long userId, UserRequest userRequest) {
        User existingUser = getUserEntityForUpdate(userId);
        userValidator.validateUsernameAvailable(userRequest.getUsername(), userId);
        userValidator.validateEmailAvailable(userRequest.getEmail(), userId);
        userConverter.updateEntity(userRequest, existingUser);
        if (userRequest.getProfileImageId() != null) {
            existingUser.setProfileImage(
                imageReferenceService.getImageUploadEntity(userId, userRequest.getProfileImageId())
            );
        }
        User updatedUser = userRepository.save(existingUser);
        return userConverter.toResponse(updatedUser);
    }

    @Override
    @Transactional(readOnly = true)
    public User getUserEntity(String username) {
        return userRepository
            .findByUsername(username)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Override
    @Transactional
    public User getRegisteredSocialUserEntity(String email, String displayName) {
        userValidator.validateEmailAvailable(email, null);
        User user = User.builder()
            .username("social_" + UUID.randomUUID())
            .email(email)
            .displayName(displayName)
            .accountStatus(AccountStatus.ACTIVE)
            .roles(Set.of(roleService.getDefaultUserRoleEntity()))
            .build();
        return userRepository.save(user);
    }

    @Override
    @Transactional
    public User getRegisteredUserEntity(String username, String password) {
        userValidator.validateNewPassword(password);
        userValidator.validateUsernameAvailable(username, null);
        User user = User.builder()
            .username(username)
            .password(passwordEncoder.encode(password))
            .accountStatus(AccountStatus.ACTIVE)
            .roles(Set.of(roleService.getDefaultUserRoleEntity()))
            .build();
        userRepository.save(user);
        return user;
    }

    @Override
    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        userValidator.validateNewPassword(newPassword);
        User user = getUserEntityForUpdate(userId);
        userValidator.validatePasswordChange(user, currentPassword, newPassword);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleResponse> getUserRoles(Long userId) {
        getUserEntity(userId);
        return roleService.getUserRoles(userId);
    }
}
