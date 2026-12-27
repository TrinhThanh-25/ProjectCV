package com.trinhthanh.marketplace.user.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.shared.idempotency.Idempotent;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.user.internal.service.ProfileService;
import com.trinhthanh.marketplace.user.internal.web.buyer.request.AvatarRequest;
import com.trinhthanh.marketplace.user.internal.web.buyer.request.ProfileRequest;
import com.trinhthanh.marketplace.user.internal.web.buyer.response.ProfileResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Profile. It acts only on the caller (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/profile")
class ProfileController {

    private final ProfileService profiles;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    ProfileController(ProfileService profiles, CurrentUserApi currentUser, ImageUrls imageUrls) {
        this.profiles = profiles;
        this.currentUser = currentUser;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "200", description = "The caller's Profile")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping
    ProfileResponse profile() {
        return ProfileResponse.from(profiles.profileOf(currentUser.id()), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The Profile with its new display name")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @Idempotent
    @PutMapping
    ProfileResponse renameProfile(@Valid @RequestBody ProfileRequest request) {
        return ProfileResponse.from(profiles.rename(currentUser.id(), request.displayName()), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The Profile with its new Avatar")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "MEDIA_IMAGE_NOT_USABLE: the Image is unknown, not the caller's or not confirmed",
            content = @Content)
    @Idempotent
    @PutMapping("/avatar")
    ProfileResponse setAvatar(@Valid @RequestBody AvatarRequest request) {
        return ProfileResponse.from(profiles.setAvatar(currentUser.id(), request.imageId()), imageUrls);
    }

    @ApiResponse(responseCode = "204", description = "The Avatar is removed, or there was none")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @Idempotent
    @DeleteMapping("/avatar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeAvatar() {
        profiles.removeAvatar(currentUser.id());
    }
}
