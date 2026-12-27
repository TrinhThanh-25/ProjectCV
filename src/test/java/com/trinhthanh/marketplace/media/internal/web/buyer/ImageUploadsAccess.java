package com.trinhthanh.marketplace.media.internal.web.buyer;

import com.trinhthanh.marketplace.media.internal.integration.ImageFixtures;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.util.UUID;
import org.springframework.test.web.servlet.MockMvc;

/** A public door to {@link ImageUploads} for audit tests of other modules: an uploaded, unconfirmed Image. */
public final class ImageUploadsAccess {

    private final ImageUploads uploads;

    public ImageUploadsAccess(MockMvc mvc) {
        this.uploads = new ImageUploads(mvc);
    }

    public UUID uploaded(Tokens t) throws Exception {
        return uploads.upload(t, "image/png", ImageFixtures.png(400, 300));
    }

    public void confirm(Tokens t, UUID id) throws Exception {
        uploads.confirm(t, id).andReturn();
    }
}
