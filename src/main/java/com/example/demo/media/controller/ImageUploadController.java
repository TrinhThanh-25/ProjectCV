package com.example.demo.media.controller;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.media.dto.CompleteUploadResponse;
import com.example.demo.media.dto.CreateUploadRequest;
import com.example.demo.media.dto.CreateUploadResponse;
import com.example.demo.media.service.ImageUploadService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/image-uploads")
@RequiredArgsConstructor
public class ImageUploadController {

    private final ImageUploadService imageUploadService;

    @PostMapping
    @PreAuthorize("hasAuthority('MEDIA_MANAGE')")
    public ResponseEntity<CreateUploadResponse> createImageUpload(
        @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateUploadRequest request
    ) {
        CreateUploadResponse response = imageUploadService.createImageUpload(JwtUtils.getUserId(jwt), request);
        return ResponseEntity.created(URI.create("/api/image-uploads/" + response.getId())).body(response);
    }

    @PostMapping("/{imageId}/complete")
    @PreAuthorize("hasAuthority('MEDIA_MANAGE')")
    public ResponseEntity<CompleteUploadResponse> completeImageUpload(
        @AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long imageId
    ) {
        return ResponseEntity.ok(imageUploadService.completeImageUpload(JwtUtils.getUserId(jwt), imageId));
    }

}
