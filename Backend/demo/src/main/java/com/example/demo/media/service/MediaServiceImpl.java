package com.example.demo.media.service;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.media.converter.MediaAssetConverter;
import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.media.dto.response.MediaAssetResponse;
import com.example.demo.media.entity.MediaAsset;
import com.example.demo.media.repository.MediaAssetRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MediaServiceImpl implements MediaService {

    private final MediaAssetRepository mediaAssetRepository;
    private final UserService userService;
    private final MediaAssetConverter mediaAssetConverter;

    public MediaServiceImpl(
        MediaAssetRepository mediaAssetRepository,
        UserService userService,
        MediaAssetConverter mediaAssetConverter
    ) {
        this.mediaAssetRepository = mediaAssetRepository;
        this.userService = userService;
        this.mediaAssetConverter = mediaAssetConverter;
    }

    @Override
    @Transactional
    public MediaAssetResponse createMediaAsset(Long userId, MediaAssetRequest mediaAssetRequest) {
        User user = userService.getUserEntity(userId);
        MediaAsset mediaAsset = mediaAssetConverter.toEntity(mediaAssetRequest);
        mediaAsset.setUser(user);
        mediaAsset = mediaAssetRepository.save(mediaAsset);
        return mediaAssetConverter.toResponse(mediaAsset);
    }

    @Override
    @Transactional(readOnly = true)
    public MediaAssetResponse getMediaAsset(Long id) {
        MediaAsset mediaAsset = getMediaAssetEntity(id);
        return mediaAssetConverter.toResponse(mediaAsset);
    }

    @Override
    @Transactional
    public MediaAssetResponse updateMediaAsset(
        Long userId,
        Long id,
        MediaAssetRequest mediaAssetRequest
    ) {
        MediaAsset mediaAsset = getMediaAssetEntity(userId, id);
        mediaAssetConverter.updateEntity(mediaAssetRequest, mediaAsset);
        mediaAsset = mediaAssetRepository.save(mediaAsset);
        return mediaAssetConverter.toResponse(mediaAsset);
    }

    @Override
    @Transactional
    public void deleteMediaAsset(Long userId, Long id) {
        MediaAsset mediaAsset = getMediaAssetEntity(userId, id);
        mediaAssetRepository.delete(mediaAsset);
    }

    private MediaAsset getMediaAssetEntity(Long id) {
        return mediaAssetRepository.findById(id).orElseThrow(this::mediaAssetNotFound);
    }

    private MediaAsset getMediaAssetEntity(Long userId, Long id) {
        return mediaAssetRepository
            .findByUserIdAndId(userId, id)
            .orElseThrow(this::mediaAssetNotFound);
    }

    private ResourceNotFoundException mediaAssetNotFound() {
        return new ResourceNotFoundException("Media asset not found");
    }
}
