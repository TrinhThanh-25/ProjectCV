package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Reading and renaming the caller's Profile (profile-and-avatar, ticket 01). */
@IntegrationTest
@AutoConfigureMockMvc
class ProfileIT {

    private final MockMvc mvc;

    ProfileIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    private static MockHttpServletRequestBuilder read(Tokens caller) {
        return get("/api/v1/me/profile").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private static MockHttpServletRequestBuilder rename(Tokens caller, String displayName) {
        return put("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"displayName":"%s"}""".formatted(displayName));
    }

    @Test
    @DisplayName("A new User's Profile has the registration's display name and no Avatar")
    void newUserProfileHasRegistrationNameAndNoAvatar() throws Exception {
        // given
        Tokens caller = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(read(caller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Test User"))
                .andExpect(jsonPath("$.avatar").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    @DisplayName("A rename returns the Profile and shows in the next read; the name is trimmed")
    void renameShowsInNextGet() throws Exception {
        // given
        Tokens caller = AuthSupport.registerMobile(mvc);

        // when
        mvc.perform(rename(caller, "  Nguyen Van A  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Nguyen Van A"));

        // then
        mvc.perform(read(caller)).andExpect(jsonPath("$.displayName").value("Nguyen Van A"));
    }

    @Test
    @DisplayName("A rename changes only the caller's own Profile")
    void renameActsOnlyOnTheCaller() throws Exception {
        // given
        Tokens caller = AuthSupport.registerMobile(mvc);
        Tokens other = AuthSupport.registerMobile(mvc);

        // when
        mvc.perform(rename(caller, "Changed")).andExpect(status().isOk());

        // then
        mvc.perform(read(other)).andExpect(jsonPath("$.displayName").value("Test User"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "TOO_LONG"})
    @DisplayName("A blank, whitespace-only or 101-character name is 400 VALIDATION_FAILED")
    void blankWhitespaceAndOver100NamesAreRefused(String name) throws Exception {
        // given
        Tokens caller = AuthSupport.registerMobile(mvc);
        String submitted = name.equals("TOO_LONG") ? "x".repeat(101) : name;

        // when / then
        mvc.perform(rename(caller, submitted))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(read(caller)).andExpect(jsonPath("$.displayName").value("Test User"));
    }

    @Test
    @DisplayName("A 100-character name passes")
    void aHundredCharacterNamePasses() throws Exception {
        // given
        Tokens caller = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(rename(caller, "x".repeat(100)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("x".repeat(100)));
    }

    @Test
    @DisplayName("Both endpoints return 401 without a token")
    void noTokenReturns401() throws Exception {
        mvc.perform(get("/api/v1/me/profile")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/me/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName":"A"}"""))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Reading the Profile runs the same statements for every User (N+1 guard)")
    void queryCountIsConstant() throws Exception {
        // given a User who has renamed once and one who has not
        Tokens first = AuthSupport.registerMobile(mvc);
        Tokens second = AuthSupport.registerMobile(mvc);
        mvc.perform(rename(second, "Renamed")).andExpect(status().isOk());

        // when
        int forFirst = QueryCounter.count(() -> mvc.perform(read(first)).andExpect(status().isOk()));
        int forSecond = QueryCounter.count(() -> mvc.perform(read(second)).andExpect(status().isOk()));

        // then
        assertThat(forSecond).isEqualTo(forFirst);
    }
}
