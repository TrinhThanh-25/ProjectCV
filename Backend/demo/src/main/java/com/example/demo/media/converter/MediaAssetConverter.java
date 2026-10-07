package com.example.demo.media.converter;

import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.media.dto.response.MediaAssetResponse;
import com.example.demo.media.entity.MediaAsset;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class MediaAssetConverter {

    public MediaAsset toEntity(MediaAssetRequest mediaAssetRequest) {
        MediaAsset mediaAsset = new MediaAsset();
        return mediaAsset;
    }

    public MediaAssetResponse toResponse(MediaAsset mediaAsset) {
        MediaAssetResponse mediaAssetResponse = new MediaAssetResponse();
        mediaAssetResponse.setId(mediaAsset.getId());
        return mediaAssetResponse;
    }

    public List<MediaAssetResponse> toResponseList(List<MediaAsset> mediaAssets) {
        return mediaAssets.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            MediaAssetRequest mediaAssetRequest,
            MediaAsset mediaAsset
    ) {

    }
}
