package com.trinhthanh.marketplace.idempotencytarget;

import static com.trinhthanh.marketplace.idempotencytarget.Targets.key;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.seen;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.send;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Idempotency-Key target, Addresses (ADR-41/42/45/46/47/49). Not on the key list of concurrency.md: MISSING_CAPABILITY. */
@Tag("idempotency-target")
@IntegrationTest
@AutoConfigureMockMvc
class AddressIdempotencyTargetIT {

    private static final String BASE = "/api/v1/me/addresses";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    AddressIdempotencyTargetIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder r, Tokens t) {
        return r.header(HttpHeaders.AUTHORIZATION, t.bearer());
    }

    private static MockHttpServletRequestBuilder create(Tokens t, String name) {
        return auth(post(BASE), t).contentType(MediaType.APPLICATION_JSON).content("""
                        {"recipientName":"%s","phone":"0901234567","line":"12 Nguyen Hue, Ben Nghe, District 1"}""".formatted(name));
    }

    private static MockHttpServletRequestBuilder edit(Tokens t, String id, String name) {
        return auth(put(BASE + "/" + id), t)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"recipientName":"%s","phone":"0901234567","line":"12 Nguyen Hue, Ben Nghe, District 1"}""".formatted(name));
    }

    private String idOf(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(response.getContentAsString(), "$.id");
    }

    private int rows(String email) {
        return Objects.requireNonNull(jdbc.queryForObject(
                "select count(*) from addresses where user_id = ?::uuid", Integer.class, db.userId(email)));
    }

    private String name(String id) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select recipient_name from addresses where id = ?::uuid", String.class, id));
    }

    @Test
    @DisplayName("ADR-41: a same-key create sent twice saves one Address and answers the same 201")
    void sameKeyCreate() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        MockHttpServletRequestBuilder request = key(create(t, "An"), "adr41");
        List<MockHttpServletResponse> r = List.of(send(mvc, request), send(mvc, request));
        assertThat(seen(r.get(1))).isEqualTo(seen(r.get(0)));
        assertThat(r.get(0).getStatus()).isEqualTo(201);
        assertThat(rows(email)).isEqualTo(1);
    }

    @Test
    @DisplayName("ADR-42: concurrent same-key creates save one Address")
    void concurrentSameKeyCreates() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        List<MockHttpServletResponse> r = Targets.together(mvc, key(create(t, "An"), "adr42"));
        assertThat(r).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
        assertThat(rows(email)).isEqualTo(1);
    }

    @Test
    @DisplayName(
            "ADR-45: a same-key update replayed after a newer update does not overwrite it, and answers as the first did")
    void updateReplayedAfterANewerUpdate() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String id = idOf(send(mvc, create(t, "Original")));
        MockHttpServletResponse first = send(mvc, key(edit(t, id, "First"), "adr45"));
        assertThat(send(mvc, edit(t, id, "Newer")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = send(mvc, key(edit(t, id, "First"), "adr45"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(name(id)).isEqualTo("Newer");
    }

    @Test
    @DisplayName("ADR-46: a same-key delete sent twice answers 204 both times")
    void sameKeyDelete() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String id = idOf(send(mvc, create(t, "An")));
        MockHttpServletRequestBuilder request = key(auth(delete(BASE + "/" + id), t), "adr46");
        assertThat(List.of(send(mvc, request).getStatus(), send(mvc, request).getStatus()))
                .containsExactly(204, 204);
        assertThat(rows(email)).isZero();
    }

    @Test
    @DisplayName("ADR-47: a same-key make-default replayed after a newer default leaves the newer default")
    void makeDefaultReplayedAfterANewerDefault() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        send(mvc, create(t, "First"));
        String x = idOf(send(mvc, create(t, "X")));
        String y = idOf(send(mvc, create(t, "Y")));
        assertThat(send(mvc, key(auth(post(BASE + "/" + x + "/make-default"), t), "adr47"))
                        .getStatus())
                .isEqualTo(204);
        assertThat(send(mvc, auth(post(BASE + "/" + y + "/make-default"), t)).getStatus())
                .isEqualTo(204);
        assertThat(send(mvc, key(auth(post(BASE + "/" + x + "/make-default"), t), "adr47"))
                        .getStatus())
                .isEqualTo(204);
        assertThat(jdbc.queryForObject(
                        "select id::text from addresses where user_id = ?::uuid and is_default",
                        String.class,
                        db.userId(email)))
                .isEqualTo(y);
    }

    @Test
    @DisplayName("ADR-49: a same-key create replayed after the Address was deleted does not bring it back")
    void createReplayedAfterTheAddressWasDeleted() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        MockHttpServletRequestBuilder request = key(create(t, "An"), "adr49");
        MockHttpServletResponse first = send(mvc, request);
        assertThat(send(mvc, auth(delete(BASE + "/" + idOf(first)), t)).getStatus())
                .isEqualTo(204);
        MockHttpServletResponse replay = send(mvc, request);
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(rows(email)).isZero();
    }
}
