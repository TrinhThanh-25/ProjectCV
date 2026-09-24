package com.example.demo.media.service;

import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.media.dto.response.MediaAssetResponse;

public interface MediaService {
    MediaAssetResponse createMediaAsset(MediaAssetRequest mediaAssetRequest);

    MediaAssetResponse getMediaAssetById(Long id);

    MediaAssetResponse updateMediaAsset(Long id, MediaAssetRequest mediaAssetRequest);

    void deleteMediaAsset(Long id);
}
