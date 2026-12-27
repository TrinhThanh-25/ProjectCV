package com.trinhthanh.marketplace.media.internal.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures.Webp;
import com.trinhthanh.marketplace.media.internal.integration.exception.ImageRejectedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class VipsImageProcessorTest {

    private final VipsImageProcessor processor = new VipsImageProcessor();

    @Test
    @DisplayName("a JPEG with EXIF orientation 6 and GPS tags comes out portrait with no metadata")
    void appliesOrientationAndStripsMetadata() {
        // given
        byte[] jpeg = ImageFixtures.jpegWithExif(600, 400, 6);

        // when
        ProcessedImage processed = processor.process(jpeg, "image/jpeg");

        // then
        for (ImageSize size : ImageSize.values()) {
            Webp webp = Webp.read(processed.bytes(size));
            assertThat(webp.height()).as("%s is portrait", size).isGreaterThan(webp.width());
            assertThat(webp.carriesMetadata()).as("%s metadata", size).isFalse();
        }
        Webp full = Webp.read(processed.bytes(ImageSize.FULL));
        assertThat(full.width()).isEqualTo(400);
        assertThat(full.height()).isEqualTo(600);
    }

    @Test
    @DisplayName("a PNG with alpha keeps its alpha channel")
    void keepsAlpha() {
        // when
        ProcessedImage processed = processor.process(ImageFixtures.pngWithAlpha(300, 200), "image/png");

        // then
        for (ImageSize size : ImageSize.values()) {
            assertThat(Webp.read(processed.bytes(size)).hasAlpha())
                    .as("%s alpha", size)
                    .isTrue();
        }
    }

    @Test
    @DisplayName("a 300 x 200 image yields three files and none is upscaled")
    void neverUpscales() {
        // when
        ProcessedImage processed = processor.process(ImageFixtures.png(300, 200), "image/png");

        // then
        assertThat(processed.webp()).containsOnlyKeys(ImageSize.values());
        Webp full = Webp.read(processed.bytes(ImageSize.FULL));
        Webp md = Webp.read(processed.bytes(ImageSize.MD));
        Webp sm = Webp.read(processed.bytes(ImageSize.SM));
        assertThat(full.width()).isEqualTo(300);
        assertThat(full.height()).isEqualTo(200);
        assertThat(md.width()).isEqualTo(300);
        assertThat(md.height()).isEqualTo(200);
        assertThat(sm.longEdge()).isEqualTo(300);
    }

    @Test
    @DisplayName("a 4000 x 3000 image yields 2048, 800 and 320 px on its long edge")
    void boundsTheLongEdge() {
        // when
        ProcessedImage processed = processor.process(ImageFixtures.jpeg(4000, 3000), "image/jpeg");

        // then
        Webp full = Webp.read(processed.bytes(ImageSize.FULL));
        assertThat(full.longEdge()).isEqualTo(2048);
        assertThat(full.height()).isEqualTo(1536);
        assertThat(Webp.read(processed.bytes(ImageSize.MD)).longEdge()).isEqualTo(800);
        assertThat(Webp.read(processed.bytes(ImageSize.SM)).longEdge()).isEqualTo(320);
    }

    @Test
    @DisplayName("a WebP upload is accepted and re-encoded")
    void acceptsWebp() {
        // given
        byte[] webp =
                processor.process(ImageFixtures.png(500, 300), "image/png").bytes(ImageSize.FULL);

        // when
        ProcessedImage processed = processor.process(webp, "image/webp");

        // then
        assertThat(Webp.read(processed.bytes(ImageSize.SM)).longEdge()).isEqualTo(320);
    }

    @Test
    @DisplayName("the size is read from the header")
    void readsDimensions() {
        // when
        ImageDimensions dimensions = processor.readDimensions(ImageFixtures.jpeg(1234, 567), "image/jpeg");

        // then
        assertThat(dimensions).isEqualTo(new ImageDimensions(1234, 567));
        assertThat(dimensions.pixels()).isEqualTo(1234L * 567);
    }

    @Test
    @DisplayName("a text file declared as image/png is refused when it is processed")
    void refusesTextDeclaredAsPng() {
        // when / then
        assertThatThrownBy(() -> processor.process(ImageFixtures.text(), "image/png"))
                .isInstanceOf(ImageRejectedException.class);
    }

    @Test
    @DisplayName("a text file declared as image/png is refused when its size is read")
    void refusesTextDeclaredAsPngWhenReadingDimensions() {
        // when / then
        assertThatThrownBy(() -> processor.readDimensions(ImageFixtures.text(), "image/png"))
                .isInstanceOf(ImageRejectedException.class);
    }

    @Test
    @DisplayName("a PNG declared as image/jpeg is refused")
    void refusesMismatchedType() {
        // when / then
        assertThatThrownBy(() -> processor.process(ImageFixtures.png(200, 200), "image/jpeg"))
                .isInstanceOf(ImageRejectedException.class);
    }

    @Test
    @DisplayName("a type outside JPEG, PNG and WebP is refused")
    void refusesUnsupportedType() {
        // when / then
        assertThatThrownBy(() -> processor.process(ImageFixtures.png(200, 200), "image/gif"))
                .isInstanceOf(ImageRejectedException.class);
    }

    @Test
    @DisplayName("a file with the right magic bytes but a broken body is refused")
    void refusesCorruptBody() {
        // given
        byte[] truncated = java.util.Arrays.copyOf(ImageFixtures.png(200, 200), 40);

        // when / then
        assertThatThrownBy(() -> processor.process(truncated, "image/png")).isInstanceOf(ImageRejectedException.class);
    }
}
