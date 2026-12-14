package com.trinhthanh.marketplace.identity.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.internal.service.auth.AuthService;
import com.trinhthanh.marketplace.identity.internal.service.google.GoogleSignInService;
import com.trinhthanh.marketplace.identity.internal.service.session.IssuedTokens;
import com.trinhthanh.marketplace.identity.internal.web.buyer.request.GoogleSignInRequest;
import com.trinhthanh.marketplace.identity.internal.web.buyer.request.LoginRequest;
import com.trinhthanh.marketplace.identity.internal.web.buyer.request.RefreshRequest;
import com.trinhthanh.marketplace.identity.internal.web.buyer.request.RegisterRequest;
import com.trinhthanh.marketplace.identity.internal.web.buyer.response.TokenResponse;
import com.trinhthanh.marketplace.shared.error.DomainException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Register, login, Google sign-in, refresh and logout. A browser gets its refresh token as a cookie, a mobile client in the body. */
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    private final AuthService auth;
    private final GoogleSignInService googleSignIn;
    private final CurrentUserApi currentUser;

    AuthController(AuthService auth, GoogleSignInService googleSignIn, CurrentUserApi currentUser) {
        this.auth = auth;
        this.googleSignIn = googleSignIn;
        this.currentUser = currentUser;
    }

    @PostMapping("/register")
    ResponseEntity<TokenResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest http,
            @RequestHeader(value = RefreshCookies.CLIENT_TYPE_HEADER, required = false) @Nullable String clientType,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) @Nullable String userAgent) {
        IssuedTokens tokens = auth.register(
                request.email(), request.password(), request.displayName(), userAgent, http.getRemoteAddr());
        return deliver(HttpStatus.CREATED, tokens, RefreshCookies.isMobile(clientType));
    }

    @PostMapping("/login")
    ResponseEntity<TokenResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest http,
            @RequestHeader(value = RefreshCookies.CLIENT_TYPE_HEADER, required = false) @Nullable String clientType,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) @Nullable String userAgent) {
        IssuedTokens tokens = auth.login(request.email(), request.password(), userAgent, http.getRemoteAddr());
        return deliver(HttpStatus.OK, tokens, RefreshCookies.isMobile(clientType));
    }

    @PostMapping("/google")
    ResponseEntity<TokenResponse> google(
            @Valid @RequestBody GoogleSignInRequest request,
            HttpServletRequest http,
            @RequestHeader(value = RefreshCookies.CLIENT_TYPE_HEADER, required = false) @Nullable String clientType,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) @Nullable String userAgent) {
        IssuedTokens tokens = googleSignIn.signIn(request.idToken(), userAgent, http.getRemoteAddr());
        return deliver(HttpStatus.OK, tokens, RefreshCookies.isMobile(clientType));
    }

    @PostMapping("/refresh")
    ResponseEntity<TokenResponse> refresh(
            @RequestBody(required = false) @Nullable RefreshRequest body,
            @CookieValue(value = RefreshCookies.NAME, required = false) @Nullable String cookie,
            HttpServletRequest http,
            @RequestHeader(value = RefreshCookies.CLIENT_TYPE_HEADER, required = false) @Nullable String clientType) {
        boolean mobile = RefreshCookies.isMobile(clientType);
        String presented = mobile ? (body == null ? null : body.refreshToken()) : cookie;
        try {
            return deliver(HttpStatus.OK, auth.refresh(presented, http.getRemoteAddr()), mobile);
        } catch (DomainException e) {
            if (e.code() == IdentityErrorCode.IDENTITY_REFRESH_TOKEN_INVALID) {
                // A failed refresh also removes the cookie, so a browser stops sending a token that is dead.
                throw new DomainException(e.code(), Map.of(HttpHeaders.SET_COOKIE, RefreshCookies.clear()));
            }
            throw e;
        }
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout() {
        auth.logout(currentUser.sessionId());
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, RefreshCookies.clear())
                .build();
    }

    private static ResponseEntity<TokenResponse> deliver(HttpStatus status, IssuedTokens tokens, boolean mobile) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(status);
        if (!mobile) {
            response.header(HttpHeaders.SET_COOKIE, RefreshCookies.issue(tokens.refreshToken()));
        }
        return response.body(TokenResponse.from(tokens, mobile));
    }
}
