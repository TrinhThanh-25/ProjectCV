package com.example.demo.admin.controller;

import com.example.demo.admin.service.AdminUserService;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.RoleName;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {
    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public ResponseEntity<List<UserResponse>> getUsers() {
        return null;
    }

    @GetMapping("/{userId}")
    public ResponseEntity<UserResponse> getUser(@PathVariable Long userId) {
        return null;
    }

    @GetMapping("/{userId}/roles")
    public ResponseEntity<List<RoleResponse>> getUserRoles(@PathVariable Long userId) {
        return null;
    }

    @PostMapping("/{userId}/roles/{roleName}")
    public ResponseEntity<Void> assignRole(
            @PathVariable Long userId,
            @PathVariable RoleName roleName) {
        return null;
    }

    @DeleteMapping("/{userId}/roles/{roleName}")
    public ResponseEntity<Void> removeRole(
            @PathVariable Long userId,
            @PathVariable RoleName roleName) {
        return null;
    }

    @PutMapping("/{userId}/status/{accountStatus}")
    public ResponseEntity<UserResponse> updateAccountStatus(
            @PathVariable Long userId,
            @PathVariable AccountStatus accountStatus) {
        return null;
    }
}
