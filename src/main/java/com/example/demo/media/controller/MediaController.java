package com.example.demo.media.controller;

import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.media.dto.response.MediaAssetResponse;
import com.example.demo.media.service.MediaService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/media")
public class MediaController {
    private final MediaService mediaService;

    public MediaController(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    @PostMapping
    public ResponseEntity<MediaAssetResponse> createMediaAsset(
            @Valid @RequestBody MediaAssetRequest mediaAssetRequest) {
        MediaAssetResponse response = mediaService.createMediaAsset(mediaAssetRequest);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<MediaAssetResponse> getMediaAssetById(@PathVariable Long id) {
        MediaAssetResponse response = mediaService.getMediaAssetById(id);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<MediaAssetResponse> updateMediaAsset(
            @PathVariable Long id,
            @Valid @RequestBody MediaAssetRequest mediaAssetRequest) {
        MediaAssetResponse response = mediaService.updateMediaAsset(id, mediaAssetRequest);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMediaAsset(@PathVariable Long id) {
        mediaService.deleteMediaAsset(id);
        return ResponseEntity.noContent().build();
    }
}
