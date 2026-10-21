package com.example.demo.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.testdata.auth.AuthTestData;
import com.example.demo.testdata.user.UserTestData;
import com.example.demo.user.entity.Permission;
import com.example.demo.user.entity.Role;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.PermissionName;
import com.example.demo.user.enums.RoleName;
import com.example.demo.user.service.UserService;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

@ExtendWith(MockitoExtension.class)
class CustomJwtAuthenticationConverterTest {

    @Mock
    private UserService userService;

    @Spy
    private AccountStatusUserDetailsChecker accountStatusUserDetailsChecker =
        new AccountStatusUserDetailsChecker();

    @InjectMocks
    private CustomJwtAuthenticationConverter converter;

    @ParameterizedTest(name = "claim type={0}")
    @MethodSource("validUserIds")
    void convert_shouldAuthenticateCurrentUser_whenUserIdIsNumericOrString(
        String description,
        Object userId
    ) {
        User user = activeUser();
        Jwt jwt = token(userId);
        when(userService.getUserEntity(1L)).thenReturn(user);

        AbstractAuthenticationToken authentication = converter.convert(jwt);

        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getName()).isEqualTo("current-name");
        assertThat(authentication.getPrincipal()).isSameAs(jwt);
        assertThat(authentication.getCredentials()).isSameAs(jwt);
    }

    @ParameterizedTest(name = "invalid claim=[{0}]")
    @ValueSource(strings = { "", " ", "abc", "0", "-1", "1.5", "9223372036854775808" })
    void convert_shouldRejectTokenWithoutUserLookup_whenUserIdIsInvalid(String userId) {
        assertThatThrownBy(() -> converter.convert(token(userId)))
            .isInstanceOf(InvalidBearerTokenException.class)
            .hasMessage("Invalid user ID in access token");

        verifyNoInteractions(userService);
    }

    @Test
    void convert_shouldRejectTokenWithoutUserLookup_whenUserIdIsMissing() {
        Jwt jwt = AuthTestData.jwtWithoutUserId();

        assertThatThrownBy(() -> converter.convert(jwt)).isInstanceOf(
            InvalidBearerTokenException.class
        );

        verifyNoInteractions(userService);
    }

    @Test
    void convert_shouldRejectToken_whenUserNoLongerExists() {
        ResourceNotFoundException exception = new ResourceNotFoundException("User not found");
        when(userService.getUserEntity(1L)).thenThrow(exception);

        assertThatThrownBy(() -> converter.convert(token(1L)))
            .isInstanceOf(InvalidBearerTokenException.class)
            .hasMessage("Access token user no longer exists")
            .hasCause(exception);
    }

    @ParameterizedTest(name = "locked account={0}")
    @EnumSource(value = AccountStatus.class, names = { "SUSPENDED", "BANNED" })
    void convert_shouldRejectLockedAccount_whenSuspendedOrBanned(AccountStatus status) {
        User user = activeUser();
        user.setAccountStatus(status);
        when(userService.getUserEntity(1L)).thenReturn(user);

        assertThatThrownBy(() -> converter.convert(token(1L))).isInstanceOf(LockedException.class);
    }

    @ParameterizedTest(name = "disabled account={0}")
    @NullSource
    @EnumSource(value = AccountStatus.class, names = "INACTIVE")
    void convert_shouldRejectDisabledAccount_whenNotActive(AccountStatus status) {
        User user = activeUser();
        user.setAccountStatus(status);
        when(userService.getUserEntity(1L)).thenReturn(user);

        assertThatThrownBy(() -> converter.convert(token(1L))).isInstanceOf(
            DisabledException.class
        );
    }

    @Test
    void convert_shouldUseCurrentAuthoritiesInsteadOfStaleTokenClaims() {
        User user = activeUser();
        Permission permission = new Permission();
        permission.setPermissionName(PermissionName.MEDIA_MANAGE);
        Role role = new Role();
        role.setRoleName(RoleName.ADMIN);
        role.setPermissions(List.of(permission));
        user.setRoles(Set.of(role));
        when(userService.getUserEntity(1L)).thenReturn(user);
        Jwt jwt = Jwt.withTokenValue("token")
            .header("alg", "HS256")
            .claim("userId", 1L)
            .claim("roles", List.of("USER"))
            .claim("authorities", List.of("PAYMENT_MANAGE"))
            .build();

        AbstractAuthenticationToken result = converter.convert(jwt);

        assertThat(result.getAuthorities())
            .extracting(GrantedAuthority::getAuthority)
            .containsExactlyInAnyOrder("ROLE_ADMIN", "MEDIA_MANAGE");
    }

    @ParameterizedTest(name = "roles={0}")
    @NullAndEmptySource
    void convert_shouldReturnNoAuthorities_whenUserHasNoRoles(Set<Role> roles) {
        User user = activeUser();
        user.setRoles(roles);
        when(userService.getUserEntity(1L)).thenReturn(user);

        assertThat(converter.convert(token(1L)).getAuthorities()).isEmpty();
    }

    @Test
    void convert_shouldDeduplicateCurrentAuthoritiesAndIgnoreUnnamedRolesAndPermissions() {
        User user = activeUser();
        Permission named = new Permission();
        named.setPermissionName(PermissionName.MEDIA_MANAGE);
        Role first = new Role();
        first.setRoleName(RoleName.ADMIN);
        first.setPermissions(List.of(named, new Permission(), named));
        Role second = new Role();
        second.setRoleName(RoleName.ADMIN);
        second.setPermissions(null);
        Role unnamed = new Role();
        unnamed.setPermissions(List.of(named));
        user.setRoles(Set.of(first, second, unnamed));
        when(userService.getUserEntity(1L)).thenReturn(user);

        AbstractAuthenticationToken result = converter.convert(token(1L));

        assertThat(result.getAuthorities())
            .extracting(GrantedAuthority::getAuthority)
            .containsExactlyInAnyOrder("ROLE_ADMIN", "MEDIA_MANAGE");
    }

    static Stream<Arguments> validUserIds() {
        return Stream.of(
            Arguments.of("Long", 1L),
            Arguments.of("Integer", 1),
            Arguments.of("String", "1")
        );
    }

    private User activeUser() {
        User user = UserTestData.activeUser();
        user.setUsername("current-name");
        return user;
    }

    private Jwt token(Object userId) {
        return AuthTestData.jwt(userId);
    }
}
