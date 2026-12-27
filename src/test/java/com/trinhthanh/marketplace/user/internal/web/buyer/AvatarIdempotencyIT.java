package com.trinhthanh.marketplace.user.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.seen;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The Idempotency-Key on the Avatar assignment: one replay test. */
@IntegrationTest
@AutoConfigureMockMvc
class AvatarIdempotencyIT {

    private final MockMvc mvc;
    private final ConfirmedImages images;

    AvatarIdempotencyIT(MockMvc mvc) {
        this.mvc = mvc;
        this.images = new ConfirmedImages(mvc);
    }

    private static MockHttpServletRequestBuilder avatar(Tokens t, UUID image) {
        return put("/api/v1/me/profile/avatar")
                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"imageId":"%s"}""".formatted(image));
    }

    @Test
    @DisplayName("AVT-22: a same-key assignment sent twice answers the same body and leaves the Avatar set")
    void sameKeyAssignment() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        UUID image = images.confirmedJpeg(t);
        MockHttpServletRequestBuilder request = keyed(avatar(t, image), "avt22");
        MockHttpServletResponse first = response(mvc, request);
        MockHttpServletResponse second = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(200);
        assertThat(seen(second)).isEqualTo(seen(first));
    }
}
