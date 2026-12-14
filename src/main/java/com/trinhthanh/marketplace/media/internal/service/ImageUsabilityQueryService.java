package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.media.api.MediaApi;
import com.trinhthanh.marketplace.media.exception.MediaErrorCode;
import com.trinhthanh.marketplace.media.internal.repository.ImageRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Answers other modules' question whether Images may be attached ({@link MediaApi}). */
@Service
@Transactional(readOnly = true)
public class ImageUsabilityQueryService implements MediaApi {

    private final ImageRepository images;

    public ImageUsabilityQueryService(ImageRepository images) {
        this.images = images;
    }

    @Override
    public void requireUsable(Set<UUID> imageIds, UUID ownerId) {
        if (imageIds.isEmpty()) {
            return;
        }
        if (images.countConfirmedOwnedBy(imageIds, ownerId) != imageIds.size()) {
            throw new DomainException(MediaErrorCode.MEDIA_IMAGE_NOT_USABLE);
        }
    }
}
