package com.trinhthanh.marketplace.media.internal.integration;

import app.photofox.vipsffm.VBlob;
import app.photofox.vipsffm.VImage;
import app.photofox.vipsffm.VipsError;
import app.photofox.vipsffm.VipsOption;
import app.photofox.vipsffm.enums.VipsSize;
import com.trinhthanh.marketplace.media.internal.integration.exception.ImageRejectedException;
import java.lang.foreign.Arena;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * libvips through vips-ffm. The loaders are the trusted ones only (JPEG, PNG, WebP): vips-ffm blocks untrusted
 * operations by default. {@code thumbnail} applies the EXIF orientation, converts to sRGB, shrinks while decoding
 * and never enlarges, and the WebP save strips all metadata. A file that libvips cannot read is rejected.
 */
@Component
public class VipsImageProcessor {

    private static final int WEBP_QUALITY = 80;

    /**
     * Reads the size from the file header without decoding the pixels, after checking that the magic bytes match
     * {@code declaredContentType}.
     *
     * @throws ImageRejectedException if the bytes are not a picture of that type
     */
    public ImageDimensions readDimensions(byte[] original, String declaredContentType) {
        requireDeclaredType(original, declaredContentType);
        try (Arena arena = Arena.ofConfined()) {
            // Loading is lazy: width and height come from the header and no pixel is decoded.
            VImage image = VImage.newFromBytes(arena, original);
            return new ImageDimensions(image.getWidth(), image.getHeight());
        } catch (VipsError e) {
            throw new ImageRejectedException("The file cannot be read as a picture", e);
        }
    }

    /**
     * Decodes the picture, applies its EXIF orientation, converts it to sRGB (alpha is kept, only the first frame of
     * an animation is used) and writes every {@link ImageSize} as WebP with no metadata.
     *
     * @throws ImageRejectedException if the bytes are not a picture of that type, or cannot be decoded
     */
    public ProcessedImage process(byte[] original, String declaredContentType) {
        requireDeclaredType(original, declaredContentType);
        try (Arena arena = Arena.ofConfined()) {
            VBlob source = VBlob.newFromBytes(arena, original);
            Map<ImageSize, byte[]> webp = new EnumMap<>(ImageSize.class);
            for (ImageSize size : ImageSize.values()) {
                VImage thumbnail = VImage.thumbnailBuffer(
                        arena,
                        source,
                        size.maxLongEdge(),
                        VipsOption.Int("height", size.maxLongEdge()),
                        VipsOption.Enum("size", VipsSize.SIZE_DOWN));
                webp.put(
                        size,
                        thumbnail
                                .webpsaveBuffer(VipsOption.Int("Q", WEBP_QUALITY), VipsOption.Boolean("strip", true))
                                .getBytes());
            }
            return new ProcessedImage(webp);
        } catch (VipsError e) {
            throw new ImageRejectedException("The file cannot be decoded as a picture", e);
        }
    }

    private static void requireDeclaredType(byte[] original, String declaredContentType) {
        if (!MagicBytes.matches(original, declaredContentType)) {
            throw new ImageRejectedException("The file is not a " + declaredContentType + " picture");
        }
    }
}
