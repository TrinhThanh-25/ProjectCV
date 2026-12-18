package com.trinhthanh.marketplace.user.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.trinhthanh.marketplace.identity.profile.ProfileApi;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Catalog-stock audit P1, PRO-14/15/16/18 and AVT-14/15/17/20: Profile and Avatar writes are single conditional
 * statements on the {@code users} row, last write wins. Racing writes must not lose each other's field, and a failed
 * write changes nothing.
 */
@IntegrationTest
@AutoConfigureMockMvc
class ProfileAvatarRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ConfirmedImages images;
    private final RecordingMailSender mail;

    @MockitoSpyBean
    ProfileApi profileApi;

    ProfileAvatarRaceIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.images = new ConfirmedImages(mvc);
        this.mail = mail;
    }

    private static MockHttpServletRequestBuilder rename(Tokens t, String name) {
        return put("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"displayName":"%s"}""".formatted(name));
    }

    private static MockHttpServletRequestBuilder setAvatar(Tokens t, UUID image) {
        return put("/api/v1/me/profile/avatar")
                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"imageId":"%s"}""".formatted(image));
    }

    private static MockHttpServletRequestBuilder removeAvatar(Tokens t) {
        return delete("/api/v1/me/profile/avatar").header(HttpHeaders.AUTHORIZATION, t.bearer());
    }

    private Callable<Integer> call(MockHttpServletRequestBuilder request) {
        return () -> mvc.perform(request).andReturn().getResponse().getStatus();
    }

    private String name(String email) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select display_name from users where email = ?", String.class, email));
    }

    private @Nullable UUID avatar(String email) {
        return jdbc.queryForObject("select avatar_image_id from users where email = ?", UUID.class, email);
    }

    @Test
    @DisplayName("PRO-14: concurrent renames both succeed and the name is one of the two sent")
    void concurrentRenames() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        assertThat(RaceSupport.raceAll(List.of(call(rename(t, "Name A")), call(rename(t, "Name B")))))
                .containsExactly(200, 200);
        assertThat(name(email)).isIn("Name A", "Name B");
    }

    @Test
    @DisplayName("PRO-15/AVT-17: a rename racing an Avatar assignment loses neither field")
    void renameRacingAvatar() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        UUID image = images.confirmedJpeg(t);
        assertThat(RaceSupport.raceAll(List.of(call(rename(t, "Renamed")), call(setAvatar(t, image)))))
                .containsExactly(200, 200);
        assertThat(name(email)).isEqualTo("Renamed");
        assertThat(avatar(email)).isEqualTo(image);
    }

    @Test
    @DisplayName("PRO-16: a rename racing an Email change proof loses neither the name nor the new email")
    void renameRacingEmailChangeProof() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        assertThat(mvc.perform(start(t, target, AuthSupport.PASSWORD))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        assertThat(RaceSupport.raceAll(List.of(call(rename(t, "Renamed")), call(prove(t, code)))))
                .containsExactly(200, 200);
        assertThat(jdbc.queryForObject("select display_name from users where email = ?", String.class, target))
                .isEqualTo("Renamed");
    }

    @Test
    @DisplayName("AVT-14: concurrent assignments of two Avatars both succeed and one of them stays")
    void twoAvatars() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        UUID a = images.confirmedJpeg(t);
        UUID b = images.confirmedJpeg(t);
        assertThat(RaceSupport.raceAll(List.of(call(setAvatar(t, a)), call(setAvatar(t, b)))))
                .containsExactly(200, 200);
        assertThat(avatar(email)).isIn(a, b);
    }

    @Test
    @DisplayName("AVT-15: an assignment racing a removal ends with the Avatar set or removed, never a dangling one")
    void assignmentRacingRemoval() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        UUID a = images.confirmedJpeg(t);
        UUID b = images.confirmedJpeg(t);
        assertThat(mvc.perform(setAvatar(t, a)).andReturn().getResponse().getStatus())
                .isEqualTo(200);
        assertThat(RaceSupport.raceAll(List.of(call(setAvatar(t, b)), call(removeAvatar(t)))))
                .containsExactly(200, 204);
        UUID final_ = avatar(email);
        assertThat(final_).isIn(b, null);
    }

    @Test
    @DisplayName("PRO-18: a rename that fails after the update changes nothing and publishes no event")
    void failedRenameChangesNothing() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String before = name(email);
        doAnswer(MethodGate.throwAfterRealCall(new IllegalStateException("fault after the rename")))
                .when((ProfileApi) AopTestUtils.getUltimateTargetObject(profileApi))
                .rename(any(), any());
        int status =
                mvc.perform(rename(t, "Never Saved")).andReturn().getResponse().getStatus();
        assertThat(status).isEqualTo(500);
        assertThat(name(email)).isEqualTo(before);
        assertThat(jdbc.queryForObject(
                        "select count(*) from event_publication where serialized_event like '%Never Saved%'",
                        Integer.class))
                .isZero();
    }

    @Test
    @DisplayName("AVT-20: an Avatar assignment that fails after the media check leaves no Avatar")
    void failedAvatarAssignmentChangesNothing() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        UUID image = images.confirmedJpeg(t);
        doAnswer(MethodGate.throwAfterRealCall(new IllegalStateException("fault after the Avatar write")))
                .when((ProfileApi) AopTestUtils.getUltimateTargetObject(profileApi))
                .changeAvatar(any(), any());
        int status = mvc.perform(setAvatar(t, image)).andReturn().getResponse().getStatus();
        assertThat(status).isEqualTo(500);
        assertThat(avatar(email)).isNull();
    }
}
