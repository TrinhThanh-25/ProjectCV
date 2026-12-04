package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The cap of 10 Addresses per User (addresses issue 03). */
@IntegrationTest
@AutoConfigureMockMvc
class AddressCapIT {

    private static final String BODY = """
            {"recipientName":"An Nguyen","phone":"0901234567","line":"12 Nguyen Hue, Ben Nghe, District 1"}""";

    private final MockMvc mvc;

    AddressCapIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    private static MockHttpServletRequestBuilder create(Tokens tokens) {
        return post("/api/v1/me/addresses")
                .header(HttpHeaders.AUTHORIZATION, tokens.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY);
    }

    private void createMany(Tokens tokens, int count) throws Exception {
        for (int i = 0; i < count; i++) {
            mvc.perform(create(tokens)).andExpect(status().isCreated());
        }
    }

    private int count(Tokens tokens) throws Exception {
        String json = mvc.perform(get("/api/v1/me/addresses").header(HttpHeaders.AUTHORIZATION, tokens.bearer()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.parse(json).read("$.length()", Integer.class);
    }

    @Test
    @DisplayName("The tenth Address is saved and the eleventh is refused with 422 USER_ADDRESS_LIMIT_REACHED")
    void eleventhIsRefused() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        createMany(tokens, 10);

        // when / then
        mvc.perform(create(tokens))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("USER_ADDRESS_LIMIT_REACHED"));
        assertThat(count(tokens)).isEqualTo(10);
    }

    @Test
    @DisplayName("Twelve creates released together save exactly 10, refuse 2 with 422, and leave one default")
    void racingCreatesStopAtTen() throws Exception {
        // given a User with no Address, and more parallel creates than the cap (concurrency.md#conditional-updates)
        Tokens tokens = AuthSupport.registerMobile(mvc);
        int attempts = 12;
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < attempts; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return mvc.perform(create(tokens)).andReturn().getResponse().getStatus();
            }));
        }

        // when
        start.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        pool.shutdown();

        // then
        assertThat(statuses).filteredOn(s -> s == 201).hasSize(10);
        assertThat(statuses).filteredOn(s -> s == 422).hasSize(2);
        assertThat(count(tokens)).isEqualTo(10);
        assertThat(defaults(tokens)).isEqualTo(1);
    }

    private int defaults(Tokens tokens) throws Exception {
        String json = mvc.perform(get("/api/v1/me/addresses").header(HttpHeaders.AUTHORIZATION, tokens.bearer()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<Object> defaults = JsonPath.read(json, "$[?(@.isDefault == true)]");
        return defaults.size();
    }
}
