package com.example.demo.media.service.impl;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.media.converter.ImageUploadConverter;
import com.example.demo.media.dto.CompleteUploadResponse;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.media.repository.ImageUploadRepository;
import com.example.demo.media.service.ImageReferenceService;
import com.example.demo.media.validator.ImageUploadValidator;
import com.example.demo.storage.service.S3StorageService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ImageReferenceServiceImpl implements ImageReferenceService {

    private final ImageUploadRepository imageUploadRepository;
    private final ImageUploadValidator imageUploadValidator;
    private final ImageUploadConverter imageUploadConverter;
    private final S3StorageService storageService;

    @Override
    public ImageUpload getImageUploadEntity(Long userId, Long imageId) {
        ImageUpload upload = getCompletedImage(imageId);
        imageUploadValidator.validateOwner(upload, userId);
        return upload;
    }

    @Override
    public List<ImageUpload> getImageUploadEntities(Long userId, List<Long> imageIds) {
        if (imageIds == null || imageIds.isEmpty()) {
            return new ArrayList<>();
        }
        imageUploadValidator.validateImageIds(imageIds);
        Map<Long, ImageUpload> imagesById = imageUploadRepository.findAllById(imageIds).stream()
            .collect(Collectors.toMap(ImageUpload::getId, Function.identity()));
        List<ImageUpload> images = new ArrayList<>();
        for (Long imageId : imageIds) {
            ImageUpload upload = imagesById.get(imageId);
            if (upload == null) {
                throw new ResourceNotFoundException("Image upload not found");
            }
            imageUploadValidator.validateOwner(upload, userId);
            imageUploadValidator.validateReady(upload);
            images.add(upload);
        }
        return images;
    }

    @Override
    public CompleteUploadResponse getImageDownload(Long imageId) {
        ImageUpload upload = getCompletedImage(imageId);
        return imageUploadConverter.toResponse(upload, storageService.generateDownloadUrl(upload.getFinalKey()));
    }

    private ImageUpload getCompletedImage(Long imageId) {
        ImageUpload upload = imageUploadRepository.findById(imageId)
            .orElseThrow(() -> new ResourceNotFoundException("Image upload not found"));
        imageUploadValidator.validateReady(upload);
        return upload;
    }
}
