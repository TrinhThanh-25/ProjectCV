package com.example.demo.media.controller;

import com.example.demo.media.dto.response.MediaAssetResponse;
import com.example.demo.media.service.MediaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/media")
public class MediaController {

    private final MediaService mediaService;

    public MediaController(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<MediaAssetResponse> getMediaAsset(@PathVariable Long id) {
        MediaAssetResponse response = mediaService.getMediaAsset(id);
        return ResponseEntity.ok(response);
    }
}
