package com.example.demo.testdata.auth;

import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.user.UserTestData.activeUser;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.auth.dto.request.RegisterRequest;
import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.auth.oauth2.entity.SocialAccount;
import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.auth.oauth2.user.GoogleOAuth2UserInfo;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.Jwt;

public final class AuthTestData {

    private AuthTestData() {}

    public static TokenResponse tokens() {
        return TokenResponse.builder().accessToken("token").refreshToken("A".repeat(43))
            .refreshTokenExpiresAt(Instant.parse("2999-01-01T00:00:00Z")).build();
    }

    public static LoginRequest loginRequest() {
        LoginRequest request = new LoginRequest();
        request.setUsername("alice");
        request.setPassword("Password123!");
        return request;
    }

    public static RegisterRequest registerRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("alice");
        request.setPassword("Password123!");
        return request;
    }

    public static ChangePasswordRequest changePasswordRequest() {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setCurrentPassword("Password123!");
        request.setNewPassword("NewPassword123!");
        return request;
    }

    public static Map<String, Object> googleAttributes() {
        return Map.of(
            "sub",
            "google-user-1",
            "email",
            "alice@example.com",
            "name",
            "Alice",
            "picture",
            "https://example.test/avatar.png"
        );
    }

    public static GoogleOAuth2UserInfo googleUserInfo() {
        return new GoogleOAuth2UserInfo(googleAttributes());
    }

    public static OidcUser oidcUser() {
        OidcIdToken token = new OidcIdToken(
            "oidc-test-token",
            Instant.now().minusSeconds(60),
            Instant.now().plusSeconds(3600),
            googleAttributes()
        );
        return new DefaultOidcUser(
            List.of(new SimpleGrantedAuthority("OIDC_USER")),
            token,
            new OidcUserInfo(googleAttributes())
        );
    }

    public static OidcUserRequest oidcUserRequest(String registrationId) {
        ClientRegistration registration = ClientRegistration.withRegistrationId(registrationId)
            .clientId("test-client")
            .clientSecret("test-secret")
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri("https://example.test/callback")
            .scope(OidcScopes.OPENID)
            .authorizationUri("https://example.test/authorize")
            .tokenUri("https://example.test/token")
            .jwkSetUri("https://example.test/jwks")
            .userNameAttributeName("sub")
            .build();
        OAuth2AccessToken accessToken = new OAuth2AccessToken(
            OAuth2AccessToken.TokenType.BEARER,
            "provider-access-token",
            Instant.now().minusSeconds(60),
            Instant.now().plusSeconds(3600)
        );
        return new OidcUserRequest(registration, accessToken, oidcUser().getIdToken());
    }

    // Decoded JWT objects for unit tests; token values are deliberately not signed.
    public static Jwt jwt(Object userId) {
        return jwtBuilder().claim("userId", userId).build();
    }

    public static Jwt jwtWithoutUserId() {
        return jwtBuilder().build();
    }

    public static Jwt activeJwt(Long userId) {
        return activeJwt(userId, Instant.now());
    }

    public static Jwt activeJwt(Long userId, Instant referenceTime) {
        return jwtBuilder()
            .claim("userId", userId)
            .issuedAt(referenceTime.minusSeconds(60))
            .expiresAt(referenceTime.plusSeconds(3600))
            .build();
    }

    public static Jwt expiredJwt(Long userId) {
        return expiredJwt(userId, Instant.now());
    }

    public static Jwt expiredJwt(Long userId, Instant referenceTime) {
        return jwtBuilder()
            .claim("userId", userId)
            .issuedAt(referenceTime.minusSeconds(7200))
            .expiresAt(referenceTime.minusSeconds(3600))
            .build();
    }

    public static SocialAccount googleAccount() {
        return SocialAccount.builder()
            .id(22L)
            .provider(SocialProvider.GOOGLE)
            .providerUserId("google-user-1")
            .providerEmail("alice@example.com")
            .linkedAt(EVENT_TIME)
            .lastLoginAt(EVENT_TIME)
            .user(activeUser())
            .build();
    }

    private static Jwt.Builder jwtBuilder() {
        return Jwt.withTokenValue("unit-test-token").header("alg", "HS256").subject("old-name");
    }
}
