package com.example.demo.media.validator;

import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.DataConsistencyException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.media.enums.ImageUploadStatus;
import com.example.demo.media.exception.InvalidImageUploadException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.FileCacheImageInputStream;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

@Component
public class ImageUploadValidator {

    private static final Map<String, String> FORMATS = Map.of(
        "image/jpeg", "JPEG", "image/png", "PNG", "image/webp", "WEBP"
    );

    public void validateRequest(String contentType) {
        if (!FORMATS.containsKey(contentType == null ? "" : contentType)) {
            throw new InvalidImageUploadException("Only image/jpeg, image/png and image/webp are supported");
        }
    }

    public void validateMetadata(ImageUpload upload, HeadObjectResponse metadata) {
        if (metadata.contentLength() == null || metadata.contentLength() <= 0) {
            throw new InvalidImageUploadException("Uploaded image must not be empty");
        }
        if (!upload.getContentType().equals(metadata.contentType())) {
            throw new InvalidImageUploadException("Stored content type does not match the upload request");
        }
        if (metadata.eTag() == null || metadata.eTag().isBlank()) {
            throw new DataConsistencyException("Storage did not return the image ETag");
        }
    }

    public void validateOwner(ImageUpload upload, Long userId) {
        if (userId == null || upload.getStagingKey() == null
            || !upload.getStagingKey().startsWith("staging/users/" + userId + "/")) {
            throw new ResourceNotFoundException("Image upload not found");
        }
    }

    public void validateReady(ImageUpload upload) {
        if (!ImageUploadStatus.COMPLETED.name().equals(upload.getStatus())
            || upload.getFinalKey() == null || upload.getFinalKey().isBlank()) {
            throw new BusinessConflictException("Image upload is not completed");
        }
    }

    public void validateImageIds(List<Long> imageIds) {
        if (imageIds.stream().anyMatch(imageId -> imageId == null || imageId <= 0)) {
            throw new InvalidImageUploadException("Image IDs must be positive");
        }
    }

    public void validateImage(InputStream stream, String contentType) {
        validateRequest(contentType);
        // Cache encoded bytes on disk without resizing or imposing a file-size limit.
        try (ImageInputStream input = new FileCacheImageInputStream(guardStream(stream), null)) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new InvalidImageUploadException("Uploaded file is not a supported image");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                if (!FORMATS.get(contentType).equals(reader.getFormatName().toUpperCase(Locale.ROOT))) {
                    throw new InvalidImageUploadException("Image bytes do not match the declared content type");
                }
                if (reader.getWidth(0) <= 0 || reader.getHeight(0) <= 0 || reader.read(0) == null) {
                    throw new InvalidImageUploadException("Uploaded image cannot be decoded");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new InvalidImageUploadException("Uploaded image is corrupt or cannot be decoded", exception);
        }
    }

    private InputStream guardStream(InputStream stream) {
        return new FilterInputStream(stream) {
            @Override
            public int read() {
                try {
                    return in.read();
                } catch (IOException exception) {
                    throw new DataConsistencyException("Could not read image from storage", exception);
                }
            }

            @Override
            public int read(byte[] bytes, int offset, int length) {
                try {
                    return in.read(bytes, offset, length);
                } catch (IOException exception) {
                    throw new DataConsistencyException("Could not read image from storage", exception);
                }
            }
        };
    }
}
