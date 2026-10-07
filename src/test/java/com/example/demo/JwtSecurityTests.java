package com.example.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;

import com.example.demo.auth.service.JwtService;
import com.example.demo.auth.security.CustomUserDetails;
import com.example.demo.auth.security.CustomJwtAuthenticationConverter;
import com.example.demo.config.JwtConfig;
import com.example.demo.user.entity.Permission;
import com.example.demo.user.entity.Role;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.PermissionName;
import com.example.demo.user.enums.RoleName;
import com.example.demo.user.service.UserAccountService;

class JwtSecurityTests {
    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    @Test
    void userDetailsExposesRolesAndPermissionsAsAuthorities() {
        Permission permission = new Permission();
        permission.setPermissionName(PermissionName.CART_MANAGE);

        Role role = new Role();
        role.setRoleName(RoleName.USER);
        role.setPermissions(List.of(permission));

        User user = new User();
        user.setUsername("thanh");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setRoles(List.of(role));

        CustomUserDetails userDetails = new CustomUserDetails(user);

        assertEquals(
                List.of("CART_MANAGE", "ROLE_USER"),
                userDetails.getAuthorities().stream()
                        .map(authority -> authority.getAuthority())
                        .sorted()
                        .toList()
        );
    }

    @Test
    void generatedTokenCanBeVerifiedAndContainsRequiredClaims() {
        JwtConfig jwtConfig = new JwtConfig(SECRET, "projectcv");
        SecretKey secretKey = jwtConfig.secretKey();
        JwtDecoder jwtDecoder = jwtConfig.jwtDecoder(secretKey);

        User user = new User();
        user.setId(42L);
        user.setUsername("thanh");

        UserAccountService userAccountService = mock(UserAccountService.class);
        when(userAccountService.findAuthenticationUser("thanh")).thenReturn(Optional.of(user));

        JwtService jwtService = new JwtService(
                jwtConfig.jwtEncoder(secretKey),
                "projectcv",
                3600,
                userAccountService
        );
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                "thanh",
                null,
                List.of(
                        new SimpleGrantedAuthority("ROLE_USER"),
                        new SimpleGrantedAuthority("CART_MANAGE")
                )
        );

        Jwt jwt = jwtDecoder.decode(jwtService.generateAccessToken(authentication));

        assertEquals("thanh", jwt.getSubject());
        assertEquals(42L, ((Number) jwt.getClaim("userId")).longValue());
        assertEquals(List.of("ROLE_USER"), jwt.getClaimAsStringList("roles"));
        assertEquals(List.of("CART_MANAGE"), jwt.getClaimAsStringList("permissions"));
        assertEquals(3600, Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()).toSeconds());
        assertEquals(3600, jwtService.getAccessTokenExpirationSeconds());

        AbstractAuthenticationToken convertedAuthentication =
                new CustomJwtAuthenticationConverter().convert(jwt);
        assertEquals("thanh", convertedAuthentication.getName());
        assertEquals(
                List.of("CART_MANAGE", "ROLE_USER"),
                convertedAuthentication.getAuthorities().stream()
                        .map(authority -> authority.getAuthority())
                        .sorted()
                        .toList()
        );
    }

    @Test
    void decoderRejectsTokenFromDifferentIssuer() {
        JwtConfig tokenConfig = new JwtConfig(SECRET, "another-service");
        JwtConfig apiConfig = new JwtConfig(SECRET, "projectcv");
        SecretKey secretKey = tokenConfig.secretKey();

        User user = new User();
        user.setId(42L);
        user.setUsername("thanh");

        UserAccountService userAccountService = mock(UserAccountService.class);
        when(userAccountService.findAuthenticationUser("thanh")).thenReturn(Optional.of(user));

        JwtService jwtService = new JwtService(
                tokenConfig.jwtEncoder(secretKey),
                "another-service",
                3600,
                userAccountService
        );
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                "thanh",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        String token = jwtService.generateAccessToken(authentication);
        JwtDecoder jwtDecoder = apiConfig.jwtDecoder(apiConfig.secretKey());

        assertThrows(JwtValidationException.class, () -> jwtDecoder.decode(token));
    }
}
