package com.example.demo.user.controller;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
@PreAuthorize("hasAuthority('PROFILE_MANAGE')")
public class MeController {

    private final UserService userService;

    public MeController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<UserResponse> getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
        Long userId = JwtUtils.getUserId(jwt);
        UserResponse userResponse = userService.getUser(userId);
        return ResponseEntity.ok(userResponse);
    }

    @PutMapping
    public ResponseEntity<UserResponse> updateCurrentUser(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody UserRequest userRequest
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        UserResponse userResponse = userService.updateUser(userId, userRequest);
        return ResponseEntity.ok(userResponse);
    }

    @GetMapping("/roles")
    public ResponseEntity<List<RoleResponse>> getCurrentUserRoles(
        @AuthenticationPrincipal Jwt jwt
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        List<RoleResponse> roleResponses = userService.getUserRoles(userId);
        return ResponseEntity.ok(roleResponses);
    }
}
