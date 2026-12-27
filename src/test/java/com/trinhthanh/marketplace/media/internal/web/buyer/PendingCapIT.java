package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The PENDING cap (media-upload issue 08, story 14), with the rate limit set high so it cannot interfere. */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "marketplace.rate-limit.limits.image-slot-user.requests=1000")
class PendingCapIT {

    private final MockMvc mvc;

    PendingCapIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    private ResultActions requestSlot(Tokens tokens) throws Exception {
        return mvc.perform(post("/api/v1/me/images")
                .header(HttpHeaders.AUTHORIZATION, tokens.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"contentType":"image/png","sizeBytes":1000}"""));
    }

    @Test
    @DisplayName(
            "the 20th PENDING slot succeeds, the 21st is 409 MEDIA_TOO_MANY_PENDING, and another User is unaffected")
    void cap() throws Exception {
        Tokens tokens = AuthSupport.registerMobile(mvc);
        for (int i = 0; i < 20; i++) {
            requestSlot(tokens).andExpect(status().isCreated());
        }

        requestSlot(tokens)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEDIA_TOO_MANY_PENDING"));

        requestSlot(AuthSupport.registerMobile(mvc)).andExpect(status().isCreated());
    }
}
