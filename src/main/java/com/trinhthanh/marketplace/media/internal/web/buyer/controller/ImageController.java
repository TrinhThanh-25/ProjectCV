package com.trinhthanh.marketplace.media.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.media.internal.service.ConfirmImageService;
import com.trinhthanh.marketplace.media.internal.service.UploadSlotService;
import com.trinhthanh.marketplace.media.internal.service.UploadSlotView;
import com.trinhthanh.marketplace.media.internal.web.buyer.request.UploadSlotRequest;
import com.trinhthanh.marketplace.media.internal.web.buyer.response.UploadSlotResponse;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Images: asking for an upload slot and Confirming an upload. Every Image here is the caller's own (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/images")
class ImageController {

    private final UploadSlotService slots;
    private final ConfirmImageService confirmation;
    private final CurrentUserApi currentUser;

    ImageController(UploadSlotService slots, ConfirmImageService confirmation, CurrentUserApi currentUser) {
        this.slots = slots;
        this.confirmation = confirmation;
        this.currentUser = currentUser;
    }

    @PostMapping
    @ApiResponse(responseCode = "201", description = "A PENDING Image and the presigned URL to PUT its file to")
    ResponseEntity<UploadSlotResponse> requestSlot(
            @Valid @RequestBody UploadSlotRequest request, @Nullable IdempotentRequest key) {
        UploadSlotView slot =
                slots.issue(currentUser.id(), request.contentType(), Math.toIntExact(request.sizeBytes()), key);
        return ResponseEntity.status(HttpStatus.CREATED).body(UploadSlotResponse.from(slot));
    }

    @PostMapping("/{id}/confirm")
    @ApiResponse(responseCode = "200", description = "The Image is confirmed; its three public URLs")
    ImageResponse confirm(@PathVariable UUID id) {
        return confirmation.confirm(currentUser.id(), id);
    }
}
