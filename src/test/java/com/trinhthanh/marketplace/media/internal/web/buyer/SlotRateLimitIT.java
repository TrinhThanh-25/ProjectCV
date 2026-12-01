package com.trinhthanh.marketplace.media.internal.web.buyer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

/** The slot rate limit (media-upload issue 08, story 14), with the PENDING cap set high so it cannot interfere. */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "marketplace.media.max-pending=1000")
class SlotRateLimitIT {

    private final MockMvc mvc;

    SlotRateLimitIT(MockMvc mvc) {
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
    @DisplayName("the 31st slot request in an hour is 429 with Retry-After")
    void rateLimit() throws Exception {
        // given 30 slots requested already
        Tokens tokens = AuthSupport.registerMobile(mvc);
        for (int i = 0; i < 30; i++) {
            requestSlot(tokens).andExpect(status().isCreated());
        }

        // when / then
        requestSlot(tokens)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("a User at the slot limit does not limit another User")
    void rateLimitIsPerUser() throws Exception {
        // given one User at the limit
        Tokens tokens = AuthSupport.registerMobile(mvc);
        for (int i = 0; i < 30; i++) {
            requestSlot(tokens).andExpect(status().isCreated());
        }
        requestSlot(tokens).andExpect(status().isTooManyRequests());

        // when / then another User asks for a slot
        requestSlot(AuthSupport.registerMobile(mvc)).andExpect(status().isCreated());
    }
}
