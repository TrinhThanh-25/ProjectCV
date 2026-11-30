package com.trinhthanh.marketplace.user.internal.web.buyer;

import com.trinhthanh.marketplace.user.internal.service.auth.AuthService;
import com.trinhthanh.marketplace.user.internal.service.session.IssuedTokens;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

    AuthController(AuthService auth) {
        this.auth = auth;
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

    private static ResponseEntity<TokenResponse> deliver(HttpStatus status, IssuedTokens tokens, boolean mobile) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(status);
        if (!mobile) {
            response.header(HttpHeaders.SET_COOKIE, RefreshCookies.issue(tokens.refreshToken()));
        }
        return response.body(TokenResponse.from(tokens, mobile));
    }
}
