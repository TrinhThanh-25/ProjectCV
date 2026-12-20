package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.trinhthanh.marketplace.identity.event.UserDisplayNameChangedEvent;
import com.trinhthanh.marketplace.media.internal.web.buyer.ImageUploadsAccess;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** A rejected rename (PRO-20) and the Avatar of a PENDING Image (AVT-18/19). */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class UserEventsAndRulesIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ImageUploadsAccess uploads;

    @Autowired
    ApplicationEvents events;

    UserEventsAndRulesIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.uploads = new ImageUploadsAccess(mvc);
    }

    @Test
    @DisplayName("PRO-20: a rejected rename publishes no display-name event")
    void rejectedRenamePublishesNothing() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        long before = events.stream(UserDisplayNameChangedEvent.class).count();
        assertThat(VerifyResetSupport.status(
                        mvc,
                        put("/api/v1/me/profile")
                                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {"displayName":"   "}""")))
                .isEqualTo(400);
        assertThat(events.stream(UserDisplayNameChangedEvent.class).count()).isEqualTo(before);
    }

    @Test
    @DisplayName(
            "AVT-18/19: a PENDING image is refused as an Avatar (422) until its Confirm commits, then it is accepted")
    void pendingImageIsNotAnAvatar() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        java.util.UUID image = uploads.uploaded(t);
        MockHttpServletRequestBuilder assign = put("/api/v1/me/profile/avatar")
                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"imageId":"%s"}""".formatted(image));
        assertThat(VerifyResetSupport.status(mvc, assign)).isEqualTo(422);
        assertThat(jdbc.queryForObject("select avatar_image_id from users where email = ?", String.class, email))
                .isNull();
        uploads.confirm(t, image);
        assertThat(VerifyResetSupport.status(mvc, assign)).isEqualTo(200);
    }
}
