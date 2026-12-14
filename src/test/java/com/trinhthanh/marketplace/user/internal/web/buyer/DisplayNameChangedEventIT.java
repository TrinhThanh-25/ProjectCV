package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.identity.event.UserDisplayNameChangedEvent;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** A rename publishes {@link UserDisplayNameChangedEvent} only when the name changes (ticket 05). */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class DisplayNameChangedEventIT {

    private final MockMvc mvc;

    DisplayNameChangedEventIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    private static MockHttpServletRequestBuilder rename(Tokens caller, String displayName) {
        return put("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"displayName":"%s"}""".formatted(displayName));
    }

    @Test
    @DisplayName("A rename publishes the trimmed new name, and saving the same name publishes nothing")
    void renamePublishesOnlyWhenTheNameChanges(ApplicationEvents events) throws Exception {
        // given
        Tokens caller = AuthSupport.registerMobile(mvc);

        // when
        mvc.perform(rename(caller, "  Nguyen Van B  ")).andExpect(status().isOk());
        mvc.perform(rename(caller, "Nguyen Van B")).andExpect(status().isOk());

        // then
        assertThat(events.stream(UserDisplayNameChangedEvent.class)
                        .filter(e -> e.displayName().equals("Nguyen Van B")))
                .singleElement()
                .satisfies(e -> assertThat(e.changedAt()).isNotNull());
    }
}
