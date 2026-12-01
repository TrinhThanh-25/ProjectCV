package com.trinhthanh.marketplace.media.internal.web.buyer;

import com.trinhthanh.marketplace.media.internal.service.UploadSlot;
import com.trinhthanh.marketplace.media.internal.service.UploadSlotService;
import com.trinhthanh.marketplace.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Images: asking for an upload slot. Every Image here is the caller's own (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/images")
class ImageController {

    private final UploadSlotService slots;
    private final CurrentUser currentUser;

    ImageController(UploadSlotService slots, CurrentUser currentUser) {
        this.slots = slots;
        this.currentUser = currentUser;
    }

    @PostMapping
    @ApiResponse(responseCode = "201", description = "A PENDING Image and the presigned URL to PUT its file to")
    ResponseEntity<UploadSlotResponse> requestSlot(@Valid @RequestBody UploadSlotRequest request) {
        UploadSlot slot = slots.issue(currentUser.id(), request.contentType(), Math.toIntExact(request.sizeBytes()));
        return ResponseEntity.created(URI.create("/api/v1/me/images/" + slot.imageId()))
                .body(new UploadSlotResponse(
                        slot.imageId(), slot.uploadUrl(), slot.requiredHeaders(), slot.expiresAt()));
    }
}
