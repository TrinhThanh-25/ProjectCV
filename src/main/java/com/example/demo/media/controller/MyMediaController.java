package com.example.demo.media.controller;

import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.media.dto.response.MediaAssetResponse;
import com.example.demo.media.service.MediaService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/media")
@PreAuthorize("hasAuthority('MEDIA_MANAGE')")
public class MyMediaController {
    private final MediaService mediaService;

    public MyMediaController(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    @PostMapping
    public ResponseEntity<MediaAssetResponse> createMediaAsset(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody MediaAssetRequest mediaAssetRequest) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        MediaAssetResponse response = mediaService.createMediaAsset(userId, mediaAssetRequest);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<MediaAssetResponse> updateMediaAsset(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody MediaAssetRequest mediaAssetRequest) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        MediaAssetResponse response = mediaService.updateMediaAsset(userId, id, mediaAssetRequest);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMediaAsset(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        mediaService.deleteMediaAsset(userId, id);
        return ResponseEntity.noContent().build();
    }
}
