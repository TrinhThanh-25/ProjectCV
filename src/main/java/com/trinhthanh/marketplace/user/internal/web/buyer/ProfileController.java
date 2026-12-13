package com.trinhthanh.marketplace.user.internal.web.buyer;

import com.trinhthanh.marketplace.identity.CurrentUserApi;
import com.trinhthanh.marketplace.user.internal.service.ProfileService;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Profile. It acts only on the caller (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/profile")
class ProfileController {

    private final ProfileService profiles;
    private final CurrentUserApi currentUser;

    ProfileController(ProfileService profiles, CurrentUserApi currentUser) {
        this.profiles = profiles;
        this.currentUser = currentUser;
    }

    @ApiResponse(responseCode = "200", description = "The caller's Profile")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping
    ProfileResponse profile() {
        return ProfileResponse.from(profiles.profileOf(currentUser.id()));
    }

    @ApiResponse(responseCode = "200", description = "The Profile with its new display name")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @PutMapping
    ProfileResponse renameProfile(@Valid @RequestBody ProfileRequest request) {
        return ProfileResponse.from(profiles.rename(currentUser.id(), request.displayName()));
    }
}
