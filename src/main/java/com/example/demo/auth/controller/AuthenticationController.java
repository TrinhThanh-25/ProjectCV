package com.example.demo.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.example.demo.auth.application.PasswordCommandApplicationService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.RequestHeader;
import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.auth.dto.request.RegisterRequest;
import com.example.demo.auth.dto.response.SessionResponse;
import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.auth.exception.InvalidRefreshTokenException;
import com.example.demo.auth.service.AuthService;
import com.example.demo.auth.service.JwtCookieService;
import com.example.demo.auth.util.JwtUtils;
import com.example.demo.common.pagination.PaginationSupport;
import com.example.demo.common.response.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {

    private static final Map<String, String> SESSION_SORT_FIELDS =
        Map.of("id", "id", "createdAt", "createdAt", "expiresAt", "expiresAt");

    private final AuthService authService;
    private final JwtCookieService jwtCookieService;

    private final PasswordCommandApplicationService passwordCommands;

    public AuthenticationController(AuthService authService, JwtCookieService jwtCookieService, PasswordCommandApplicationService passwordCommands) {
        this.passwordCommands = passwordCommands;
        this.authService = authService;
        this.jwtCookieService = jwtCookieService;
    }

    @PostMapping("/register")
    public ResponseEntity<Void> register(
        @Valid @RequestBody RegisterRequest registerRequest,
        HttpServletResponse servletResponse
    ) {
        TokenResponse tokens = authService.register(registerRequest);
        jwtCookieService.writeTokens(servletResponse, tokens);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/login")
    public ResponseEntity<Void> login(
        @Valid @RequestBody LoginRequest loginRequest,
        HttpServletResponse servletResponse
    ) {
        TokenResponse tokens = authService.login(loginRequest);
        jwtCookieService.writeTokens(servletResponse, tokens);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse servletResponse) {
        authService.logout(jwtCookieService.getRefreshToken(request));
        jwtCookieService.clearTokens(servletResponse);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-others")
    public ResponseEntity<Void> logoutOtherSessions(
        @AuthenticationPrincipal Jwt jwt,
        HttpServletRequest request
    ) {
        authService.logoutOtherSessions(JwtUtils.getUserId(jwt), jwtCookieService.getRefreshToken(request));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sessions")
    public ResponseEntity<PageResponse<SessionResponse>> getSessions(
        @AuthenticationPrincipal Jwt jwt,
        HttpServletRequest request,
        @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
        @RequestParam MultiValueMap<String, String> parameters
    ) {
        PageResponse<SessionResponse> sessions = authService.getSessions(JwtUtils.getUserId(jwt),
            jwtCookieService.getRefreshToken(request),
            PaginationSupport.prepare(pageable, SESSION_SORT_FIELDS, parameters));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(sessions);
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Void> logoutSession(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable UUID sessionId
    ) {
        authService.logoutSession(JwtUtils.getUserId(jwt), sessionId);
        return ResponseEntity.noContent().build();
    }

    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
        required = true, description = "Reuse the same key for the same logical command; success-only replay",
        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
    @ApiResponse(responseCode = "204", description = "Original committed empty success", content = @Content)
    @PutMapping("/password")
    public ResponseEntity<byte[]> changePassword(
        @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest changePasswordRequest,
        @RequestHeader HttpHeaders headers
    ) {
        return passwordCommands.change(JwtUtils.getUserId(jwt), changePasswordRequest, headers);
    }

    @PostMapping("/refresh")
    public ResponseEntity<Void> refreshAccessToken(HttpServletRequest request, HttpServletResponse servletResponse) {
        try {
            TokenResponse tokens = authService.refresh(jwtCookieService.getRefreshToken(request));
            jwtCookieService.writeTokens(servletResponse, tokens);
            return ResponseEntity.noContent().build();
        } catch (InvalidRefreshTokenException exception) {
            jwtCookieService.clearTokens(servletResponse);
            throw exception;
        }
    }
}
