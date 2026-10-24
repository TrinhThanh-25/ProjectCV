package com.example.demo.media.controller;

import com.example.demo.media.dto.CompleteUploadResponse;
import com.example.demo.media.service.ImageReferenceService;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/images")
@RequiredArgsConstructor
public class ImageReferenceController {

    private final ImageReferenceService imageReferenceService;

    @GetMapping("/{imageId}/download")
    public ResponseEntity<CompleteUploadResponse> getImageDownload(@PathVariable @Positive Long imageId) {
        return ResponseEntity.ok(imageReferenceService.getImageDownload(imageId));
    }
}
