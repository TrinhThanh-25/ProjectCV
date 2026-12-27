package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures;
import com.trinhthanh.marketplace.media.internal.web.buyer.ImageUploads;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.util.UUID;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Gets Images the way a client does, through {@code media}'s endpoints and a real PUT to MinIO, for tests of the
 * modules that attach an Image. Never inserts {@code images} rows (testing.md).
 */
public final class ConfirmedImages {

    private final ImageUploads uploads;

    public ConfirmedImages(MockMvc mvc) {
        this.uploads = new ImageUploads(mvc);
    }

    /** Uploads a small generated JPEG for {@code owner} and Confirms it. Returns the Image ID. */
    public UUID confirmedJpeg(Tokens owner) throws Exception {
        UUID id = pendingJpeg(owner);
        uploads.confirm(owner, id).andExpect(status().isOk());
        return id;
    }

    /** Uploads a small generated JPEG for {@code owner} and leaves it PENDING. Returns the Image ID. */
    public UUID pendingJpeg(Tokens owner) throws Exception {
        return uploads.upload(owner, "image/jpeg", ImageFixtures.jpeg(300, 200));
    }
}
