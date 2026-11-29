package com.example.demo.user.service;

import static com.example.demo.testdata.media.ImageUploadTestData.image;
import static com.example.demo.testdata.shop.ShopTestData.activeShop;
import static com.example.demo.testdata.user.UserTestData.activeUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyLong;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.service.ReviewStatisticsService;
import com.example.demo.engagement.service.UserShopFollowStatisticsService;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.media.service.ImageReferenceService;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.service.ShopService;
import com.example.demo.user.converter.UserConverter;
import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.dto.response.UserProfileResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.entity.Role;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.exception.IncorrectCurrentPasswordException;
import com.example.demo.user.exception.InvalidPasswordException;
import com.example.demo.user.exception.UserAlreadyExistsException;
import com.example.demo.user.repository.UserRepository;
import com.example.demo.user.service.impl.UserServiceImpl;
import com.example.demo.user.validator.UserValidator;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    EntityManager entityManager;

    @Mock
    UserRepository userRepository;

    @Mock
    UserConverter userConverter;

    @Mock
    ShopService shopService;

    @Mock
    UserShopFollowStatisticsService userShopFollowStatisticsService;

    @Mock
    ReviewStatisticsService reviewStatisticsService;

    @Mock
    PasswordEncoder passwordEncoder;

    @Mock
    RoleService roleService;

    @Mock
    UserValidator userValidator;

    @Mock
    ImageReferenceService imageReferenceService;

    private UserServiceImpl service;

    private User user;

    @BeforeEach
    void setUp() {
        service = new UserServiceImpl(
            userRepository,
            userConverter,
            shopService,
            userShopFollowStatisticsService,
            reviewStatisticsService,
            passwordEncoder,
            roleService,
            userValidator,
            imageReferenceService
        );
        user = activeUser();
        ReflectionTestUtils.setField(service, "entityManager", entityManager);
        user.setPassword("old-hash");
    }

    @Test
    void getUser_shouldReturnUserResponse() {
        givenExistingUser();
        UserResponse response = new UserResponse();
        when(userConverter.toResponse(user)).thenReturn(response);

        assertThat(service.getUser(1L)).isSameAs(response);
    }

    @Test
    void getUser_shouldThrowNotFound_whenUserDoesNotExist() {
        assertThrows(ResourceNotFoundException.class, () -> service.getUser(1L));

        verifyNoInteractions(userConverter);
    }

    @Test
    void getUserProfile_shouldReturnProfile_whenUserHasNoShop() {
        givenExistingUser();
        when(userShopFollowStatisticsService.getActiveShopFollowingCount(1L)).thenReturn(3L);
        when(shopService.getOwnedShopEntity(1L)).thenReturn(Optional.empty());
        UserProfileResponse response = new UserProfileResponse();
        when(userConverter.toProfileResponse(user, 3L, 0L, 0.0)).thenReturn(response);

        assertThat(service.getUserProfile(1L)).isSameAs(response);

        verifyNoInteractions(reviewStatisticsService);
        verify(userShopFollowStatisticsService, never()).getShopFollowerCount(anyLong());
    }

    @ParameterizedTest(name = "following={0}, followers={1}, owned shop rating={2}")
    @CsvSource({ "3,7,4.5", "0,0,0.0" })
    void getUserProfile_shouldIncludeShopStatistics_whenUserOwnsShop(
        long followingCount, long followerCount, double rating
    ) {
        givenExistingUser();
        Shop shop = activeShop();
        shop.setId(9L);
        when(shopService.getOwnedShopEntity(1L)).thenReturn(Optional.of(shop));
        when(userShopFollowStatisticsService.getActiveShopFollowingCount(1L)).thenReturn(followingCount);
        when(userShopFollowStatisticsService.getShopFollowerCount(9L)).thenReturn(followerCount);
        when(reviewStatisticsService.getShopRating(9L)).thenReturn(rating);
        UserProfileResponse response = new UserProfileResponse();
        when(userConverter.toProfileResponse(user, followingCount, followerCount, rating)).thenReturn(response);

        assertThat(service.getUserProfile(1L)).isSameAs(response);
    }

    @Test
    void getUserProfile_shouldThrowNotFound_whenUserDoesNotExist() {
        assertThrows(ResourceNotFoundException.class, () -> service.getUserProfile(1L));

        verifyNoInteractions(
            shopService,
            userShopFollowStatisticsService,
            reviewStatisticsService,
            userConverter
        );
    }

    @Test
    void getUserEntity_shouldReturnUser_whenIdExists() {
        givenExistingUser();

        assertThat(service.getUserEntity(1L)).isSameAs(user);
    }

    @Test
    void getUserEntity_shouldThrowNotFound_whenIdDoesNotExist() {
        assertThrows(ResourceNotFoundException.class, () -> service.getUserEntity(1L));
    }

    @Test
    void getUserEntity_shouldReturnUser_whenUsernameExists() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));

        assertThat(service.getUserEntity("alice")).isSameAs(user);
    }

    @Test
    void getUserEntity_shouldThrowNotFound_whenUsernameDoesNotExist() {
        assertThrows(ResourceNotFoundException.class, () -> service.getUserEntity("missing"));
    }

    @Test
    void updateUser_shouldValidateAndPersistChanges_whenUserExists() {
        UserRequest request = request();
        givenExistingUser();
        User saved = User.builder().id(1L).username("updated").build();
        when(userRepository.save(user)).thenReturn(saved);
        UserResponse response = new UserResponse();
        when(userConverter.toResponse(saved)).thenReturn(response);

        assertThat(service.updateUser(1L, request)).isSameAs(response);

        InOrder order = inOrder(userValidator, userConverter, userRepository);
        order.verify(userValidator).validateUsernameAvailable("updated", 1L);
        order.verify(userValidator).validateEmailAvailable("updated@example.com", 1L);
        order.verify(userConverter).updateEntity(request, user);
        order.verify(userRepository).save(user);
        order.verify(userConverter).toResponse(saved);
    }

    @Test
    void updateUser_shouldAssignExistingProfileImage_whenImageIdIsProvided() {
        UserRequest request = request();
        request.setProfileImageId(20L);
        ImageUpload image = image(20L);
        givenExistingUser();
        when(imageReferenceService.getImageUploadEntity(1L, 20L)).thenReturn(image);
        when(userRepository.save(user)).thenReturn(user);

        service.updateUser(1L, request);

        assertThat(user.getProfileImage()).isSameAs(image);
    }

    @Test
    void updateUser_shouldPreserveAvatar_whenImageFieldIsOmitted() {
        ImageUpload previous = image(20L);
        user.setProfileImage(previous);
        UserRequest request = request();
        givenPersistableUser();

        service.updateUser(1L, request);

        assertThat(user.getProfileImage()).isSameAs(previous);
        verifyNoInteractions(imageReferenceService);
    }

    @Test
    void updateUser_shouldRemoveAvatar_whenImageFieldIsExplicitlyNull() {
        user.setProfileImage(image(20L));
        UserRequest request = request();
        request.setProfileImageId(null);
        givenPersistableUser();

        service.updateUser(1L, request);

        assertThat(user.getProfileImage()).isNull();
        verify(userRepository).save(user);
        verifyNoInteractions(imageReferenceService);
    }

    @Test
    void updateUser_shouldNotSaveUser_whenProfileImageDoesNotExist() {
        UserRequest request = request();
        request.setProfileImageId(99L);
        givenExistingUser();
        when(imageReferenceService.getImageUploadEntity(1L, 99L))
            .thenThrow(new ResourceNotFoundException("Image media not found"));

        assertThrows(ResourceNotFoundException.class, () -> service.updateUser(1L, request));

        verify(userRepository, never()).save(any());
    }

    @Test
    void updateUser_shouldThrowNotFound_whenUserDoesNotExist() {
        assertThrows(ResourceNotFoundException.class, () -> service.updateUser(1L, request()));

        verifyNoInteractions(userValidator, userConverter);
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateUser_shouldPreserveUser_whenUsernameIsUnavailable() {
        givenExistingUser();
        doThrow(new UserAlreadyExistsException("Username exists"))
            .when(userValidator)
            .validateUsernameAvailable("updated", 1L);

        assertThrows(UserAlreadyExistsException.class, () -> service.updateUser(1L, request()));

        verifyNoInteractions(userConverter);
        verify(userRepository, never()).save(any());
        verify(userValidator, never()).validateEmailAvailable(anyString(), anyLong());
    }

    @Test
    void updateUser_shouldPreserveUser_whenEmailIsUnavailable() {
        givenExistingUser();
        doThrow(new UserAlreadyExistsException("Email exists"))
            .when(userValidator)
            .validateEmailAvailable("updated@example.com", 1L);

        assertThrows(UserAlreadyExistsException.class, () -> service.updateUser(1L, request()));

        verifyNoInteractions(userConverter);
        verify(userRepository, never()).save(any());
    }

    @Test
    void getRegisteredSocialUserEntity_shouldRegisterUserWithoutLocalPassword() {
        Role role = new Role();
        when(roleService.getDefaultUserRoleEntity()).thenReturn(role);
        User saved = User.builder().id(8L).build();
        when(userRepository.save(any(User.class))).thenReturn(saved);

        assertThat(
            service.getRegisteredSocialUserEntity(
                "alice@example.com",
                "Alice"
            )
        ).isSameAs(saved);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(captor.capture());

        User created = captor.getValue();

        assertAll(
            () -> assertThat(created.getUsername().startsWith("social_")).isTrue(),
            () -> assertDoesNotThrow(() -> UUID.fromString(created.getUsername().substring(7))),
            () -> assertThat(created.getEmail()).isEqualTo("alice@example.com"),
            () -> assertThat(created.getDisplayName()).isEqualTo("Alice"),
            () -> assertThat(created.getProfileImage()).isNull(),
            () -> assertThat(created.getAccountStatus()).isEqualTo(AccountStatus.ACTIVE),
            () -> assertThat(created.getRoles()).isEqualTo(Set.of(role)),
            () -> assertThat(created.getPassword()).isNull()
        );

        verifyNoInteractions(passwordEncoder);
        verify(userValidator).validateEmailAvailable("alice@example.com", null);
    }

    @Test
    void getRegisteredSocialUserEntity_shouldRejectExistingEmailBeforeCreatingUser() {
        doThrow(new UserAlreadyExistsException("Email already exists"))
            .when(userValidator)
            .validateEmailAvailable("alice@example.com", null);

        assertThrows(UserAlreadyExistsException.class, () ->
            service.getRegisteredSocialUserEntity(
                "alice@example.com",
                "Alice"
            )
        );

        verifyNoInteractions(userRepository, roleService, passwordEncoder);
    }

    @Test
    void getRegisteredUserEntity_shouldAssignEncodedPasswordAndDefaultRole() {
        Role role = new Role();
        when(roleService.getDefaultUserRoleEntity()).thenReturn(role);
        when(passwordEncoder.encode("password123")).thenReturn("encoded-password");
        User registered = service.getRegisteredUserEntity("alice", "password123");

        assertAll(
            () -> assertThat(registered.getUsername()).isEqualTo("alice"),
            () -> assertThat(registered.getPassword()).isEqualTo("encoded-password"),
            () -> assertThat(registered.getAccountStatus()).isEqualTo(AccountStatus.ACTIVE),
            () -> assertThat(registered.getRoles()).isEqualTo(Set.of(role))
        );

        verify(userRepository).save(registered);

        InOrder order = inOrder(userValidator, passwordEncoder, userRepository);
        order.verify(userValidator).validateNewPassword("password123");
        order.verify(userValidator).validateUsernameAvailable("alice", null);
        order.verify(passwordEncoder).encode("password123");
        order.verify(userRepository).save(registered);
    }

    @Test
    void getRegisteredUserEntity_shouldRejectRegistration_whenPasswordIsInvalid() {
        doThrow(new InvalidPasswordException("Invalid password"))
            .when(userValidator)
            .validateNewPassword("short");

        assertThrows(InvalidPasswordException.class, () ->
            service.getRegisteredUserEntity("alice", "short")
        );

        verifyNoInteractions(userRepository, passwordEncoder, roleService);
    }

    @Test
    void getRegisteredUserEntity_shouldRejectRegistration_whenUsernameAlreadyExists() {
        doThrow(new UserAlreadyExistsException("Username exists"))
            .when(userValidator)
            .validateUsernameAvailable("alice", null);

        assertThrows(UserAlreadyExistsException.class, () ->
            service.getRegisteredUserEntity("alice", "password123")
        );

        verifyNoInteractions(userRepository, passwordEncoder, roleService);
    }

    @Test
    void changePassword_shouldUpdatePassword_whenValidationSucceeds() {
        givenExistingUser();
        when(passwordEncoder.encode("new-password")).thenReturn("new-hash");
        service.changePassword(1L, "current-password", "new-password");

        assertThat(user.getPassword()).isEqualTo("new-hash");

        InOrder order = inOrder(userValidator, passwordEncoder, userRepository);
        order.verify(userValidator).validateNewPassword("new-password");
        order.verify(userRepository).findById(1L);
        order
            .verify(userValidator)
            .validatePasswordChange(user, "current-password", "new-password");
        order.verify(passwordEncoder).encode("new-password");
        order.verify(userRepository).save(user);
    }

    @Test
    void changePassword_shouldPreservePassword_whenCurrentPasswordIsIncorrect() {
        givenExistingUser();
        doThrow(new IncorrectCurrentPasswordException("Incorrect password"))
            .when(userValidator)
            .validatePasswordChange(user, "wrong", "new-password");

        assertThrows(IncorrectCurrentPasswordException.class, () ->
            service.changePassword(1L, "wrong", "new-password")
        );
        assertThat(user.getPassword()).isEqualTo("old-hash");

        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).save(any());
    }

    @Test
    void changePassword_shouldRejectRequestBeforeUserLookup_whenNewPasswordIsInvalid() {
        doThrow(new InvalidPasswordException("Invalid password"))
            .when(userValidator)
            .validateNewPassword("short");

        assertThrows(InvalidPasswordException.class, () ->
            service.changePassword(1L, "current", "short")
        );

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void changePassword_shouldThrowNotFound_whenUserDoesNotExist() {
        assertThrows(ResourceNotFoundException.class, () ->
            service.changePassword(1L, "current", "new-password")
        );

        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).save(any());
    }

    @Test
    void getUserRoles_shouldReturnRoles_whenUserExists() {
        givenExistingUser();
        List<RoleResponse> roles = List.of(new RoleResponse());
        when(roleService.getUserRoles(1L)).thenReturn(roles);

        assertThat(service.getUserRoles(1L)).isSameAs(roles);
    }

    @Test
    void getUserRoles_shouldThrowNotFound_whenUserDoesNotExist() {
        assertThrows(ResourceNotFoundException.class, () -> service.getUserRoles(1L));

        verifyNoInteractions(roleService);
    }

    private void givenExistingUser() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    private void givenPersistableUser() {
        givenExistingUser();
        when(userRepository.save(user)).thenReturn(user);
    }

    private UserRequest request() {
        UserRequest request = new UserRequest();
        request.setUsername("updated");
        request.setEmail("updated@example.com");
        return request;
    }
}
