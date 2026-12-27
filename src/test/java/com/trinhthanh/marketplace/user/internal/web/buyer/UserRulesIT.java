package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** P2 rules of the Profile, Avatar and Addresses (PRO-04/13, AVT-04/05/10/16, ADR-30/37/38). */
@IntegrationTest
@AutoConfigureMockMvc
class UserRulesIT {

    private static final String ADDRESSES = "/api/v1/me/addresses";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    UserRulesIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Callable<Integer> call(MockHttpServletRequestBuilder request) {
        return () -> VerifyResetSupport.status(mvc, request);
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder r, Tokens t) {
        return r.header(HttpHeaders.AUTHORIZATION, t.bearer());
    }

    private String body(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse().getContentAsString();
    }

    private static MockHttpServletRequestBuilder rename(Tokens t, String json) {
        return auth(put("/api/v1/me/profile"), t)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
    }

    @Test
    @DisplayName("PRO-04: a missing, null, blank or oversized display name is a 400 and changes nothing")
    void invalidDisplayNames() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String before = Objects.requireNonNull(
                jdbc.queryForObject("select display_name from users where email = ?", String.class, email));
        for (String json : List.of(
                "{}",
                "{\"displayName\":null}",
                "{\"displayName\":\"   \"}",
                "{\"displayName\":\"" + "x".repeat(500) + "\"}")) {
            assertThat(VerifyResetSupport.status(mvc, rename(t, json))).as(json).isEqualTo(400);
        }
        assertThat(jdbc.queryForObject("select display_name from users where email = ?", String.class, email))
                .isEqualTo(before);
    }

    @Test
    @DisplayName("PRO-13: /me and the Profile carry no password hash, token or Google subject")
    void noSecretsInTheProfile() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        String me = body(auth(get("/api/v1/me"), t)).toLowerCase(java.util.Locale.ROOT);
        String profile = body(auth(get("/api/v1/me/profile"), t)).toLowerCase(java.util.Locale.ROOT);
        for (String text : List.of(me, profile)) {
            assertThat(text).doesNotContain("passwordhash", "password_hash", "refreshtoken", "googlesub", "google_sub");
        }
    }

    private static MockHttpServletRequestBuilder avatar(Tokens t, String imageId) {
        return auth(put("/api/v1/me/profile/avatar"), t)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"imageId":"%s"}""".formatted(imageId));
    }

    @Test
    @DisplayName("AVT-04/16: removing an absent Avatar, and two concurrent removals, answer 204")
    void removeAbsentAvatar() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        assertThat(VerifyResetSupport.status(mvc, auth(delete("/api/v1/me/profile/avatar"), t)))
                .isEqualTo(204);
        assertThat(RaceSupport.raceAll(List.of(
                        call(auth(delete("/api/v1/me/profile/avatar"), t)),
                        call(auth(delete("/api/v1/me/profile/avatar"), t)))))
                .containsExactly(204, 204);
    }

    @Test
    @DisplayName(
            "AVT-05/10: assigning the same image again is a 200 with the Avatar unchanged; a malformed id is a 400")
    void reassignAndMalformed() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        UUID image = images.confirmedJpeg(t);
        assertThat(VerifyResetSupport.status(mvc, avatar(t, image.toString()))).isEqualTo(200);
        assertThat(VerifyResetSupport.status(mvc, avatar(t, image.toString()))).isEqualTo(200);
        assertThat(jdbc.queryForObject("select avatar_image_id from users where email = ?", UUID.class, email))
                .isEqualTo(image);
        assertThat(VerifyResetSupport.status(mvc, avatar(t, "not-a-uuid"))).isEqualTo(400);
    }

    private static String addressBody(String name, String line) {
        return """
                {"recipientName":"%s","phone":"0901234567","line":"%s"}""".formatted(name, line);
    }

    private String newAddress(Tokens t, String name) throws Exception {
        return JsonPath.read(
                body(auth(post(ADDRESSES), t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressBody(name, "12 Nguyen Hue, Ben Nghe, District 1"))),
                "$.id");
    }

    @Test
    @DisplayName("ADR-30: concurrent make-default of the same Address answers 204 twice and leaves one default")
    void concurrentMakeDefaultOfOne() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        newAddress(t, "First");
        String target = newAddress(t, "Second");
        assertThat(RaceSupport.raceAll(List.of(
                        call(auth(post(ADDRESSES + "/" + target + "/make-default"), t)),
                        call(auth(post(ADDRESSES + "/" + target + "/make-default"), t)))))
                .containsExactly(204, 204);
        assertThat(jdbc.queryForObject(
                        "select count(*) from addresses where user_id = ?::uuid and is_default",
                        Integer.class,
                        db.userId(email)))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("ADR-37: concurrent updates of one Address leave the fields of exactly one of them")
    void concurrentUpdatesAreWholeRowLastWriteWins() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        String id = newAddress(t, "Original");
        List<Integer> r = RaceSupport.raceAll(List.of(
                call(auth(put(ADDRESSES + "/" + id), t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressBody("Name One", "1 Line One Street, Ward, District"))),
                call(auth(put(ADDRESSES + "/" + id), t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressBody("Name Two", "2 Line Two Street, Ward, District")))));
        assertThat(r).containsExactly(200, 200);
        var row = jdbc.queryForMap("select recipient_name, line from addresses where id = ?::uuid", id);
        assertThat(row.get("recipient_name") + "|" + row.get("line"))
                .isIn("Name One|1 Line One Street, Ward, District", "Name Two|2 Line Two Street, Ward, District");
    }

    @Test
    @DisplayName("ADR-38: two Users creating Addresses together each get their own, as their own default")
    void differentUsersAreIsolated() throws Exception {
        String e1 = AuthSupport.newEmail();
        String e2 = AuthSupport.newEmail();
        Tokens t1 = AuthSupport.register(mvc, e1, true);
        Tokens t2 = AuthSupport.register(mvc, e2, true);
        MockHttpServletRequestBuilder c1 = auth(post(ADDRESSES), t1)
                .contentType(MediaType.APPLICATION_JSON)
                .content(addressBody("One", "12 Nguyen Hue, Ben Nghe, District 1"));
        MockHttpServletRequestBuilder c2 = auth(post(ADDRESSES), t2)
                .contentType(MediaType.APPLICATION_JSON)
                .content(addressBody("Two", "12 Nguyen Hue, Ben Nghe, District 1"));
        assertThat(RaceSupport.raceAll(List.of(call(c1), call(c2)))).containsExactly(201, 201);
        for (String email : List.of(e1, e2)) {
            assertThat(jdbc.queryForObject(
                            "select count(*) from addresses where user_id = ?::uuid and is_default",
                            Integer.class,
                            db.userId(email)))
                    .isEqualTo(1);
        }
    }
}
