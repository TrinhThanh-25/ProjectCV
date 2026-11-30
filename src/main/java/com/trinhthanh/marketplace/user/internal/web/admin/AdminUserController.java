package com.trinhthanh.marketplace.user.internal.web.admin;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.shared.security.CurrentUser;
import com.trinhthanh.marketplace.user.internal.service.admin.AdminUserService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What an Admin does to a User. Every route under {@code /api/v1/admin} needs {@code ADMIN} (SecurityConfiguration). */
@RestController
@RequestMapping("/api/v1/admin/users")
class AdminUserController {

    private final AdminUserService admin;
    private final CurrentUser currentUser;

    AdminUserController(AdminUserService admin, CurrentUser currentUser) {
        this.admin = admin;
        this.currentUser = currentUser;
    }

    @PostMapping("/{id}/suspend")
    ResponseEntity<Void> suspend(@PathVariable UUID id, @Valid @RequestBody SuspendRequest request) {
        admin.suspend(currentUser.id(), new UserId(id), request.reason());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/reinstate")
    ResponseEntity<Void> reinstate(@PathVariable UUID id) {
        admin.reinstate(currentUser.id(), new UserId(id));
        return ResponseEntity.noContent().build();
    }
}
