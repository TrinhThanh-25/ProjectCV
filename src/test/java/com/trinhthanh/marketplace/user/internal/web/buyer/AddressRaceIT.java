package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.user.internal.repository.AddressRepository;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Catalog-stock audit P1, ADR-26/28/31..36 and ADR-50..52: every Address write locks the owner's User row first, so
 * racing writes must leave at most 10 Addresses and exactly one default (zero when none remain), never a stale write
 * that brings a deleted Address back, and a rolled-back write changes nothing.
 */
@IntegrationTest
@AutoConfigureMockMvc
class AddressRaceIT {

    private static final String BASE = "/api/v1/me/addresses";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    @MockitoSpyBean
    AddressRepository addressRepository;

    AddressRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder r, Tokens t) {
        return r.header(HttpHeaders.AUTHORIZATION, t.bearer());
    }

    private static String body(String name, boolean makeDefault) {
        return """
                {"recipientName":"%s","phone":"0901234567","line":"12 Nguyen Hue, Ben Nghe, District 1","makeDefault":%s}""".formatted(name, makeDefault);
    }

    private Callable<Integer> create(Tokens t, String name, boolean makeDefault) {
        return () -> mvc.perform(auth(post(BASE), t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(name, makeDefault)))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private String created(Tokens t, String name, boolean makeDefault) throws Exception {
        String json = mvc.perform(auth(post(BASE), t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(name, makeDefault)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private Callable<Integer> call(MockHttpServletRequestBuilder request) {
        return () -> mvc.perform(request).andReturn().getResponse().getStatus();
    }

    private int count(String sql, String user) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, Integer.class, user));
    }

    /** At most 10 rows, and exactly one default when any remain. */
    private void assertConsistent(String email) {
        String user = db.userId(email);
        int total = count("select count(*) from addresses where user_id = ?::uuid", user);
        int defaults = count("select count(*) from addresses where user_id = ?::uuid and is_default", user);
        assertThat(total).isLessThanOrEqualTo(10);
        assertThat(defaults).as("defaults among %s addresses", total).isEqualTo(total == 0 ? 0 : 1);
    }

    private List<Map<String, @Nullable Object>> rows(String email) {
        return jdbc.queryForList(
                "select id::text as id, recipient_name, is_default from addresses where user_id = ?::uuid order by created_at, id",
                db.userId(email));
    }

    @Test
    @DisplayName("ADR-26: two first-Address creates released together keep two rows and one default")
    void twoFirstCreates() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        assertThat(RaceSupport.raceAll(List.of(create(t, "A", false), create(t, "B", false))))
                .containsExactly(201, 201);
        assertThat(rows(email)).hasSize(2);
        assertConsistent(email);
    }

    @Test
    @DisplayName("ADR-28: several creates with makeDefault true leave one default, the cap and all created")
    void severalDefaultCreates() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        created(t, "First", false);
        List<Integer> statuses = RaceSupport.raceAll(
                List.of(create(t, "A", true), create(t, "B", true), create(t, "C", true), create(t, "D", true)));
        assertThat(statuses).containsOnly(201);
        assertThat(rows(email)).hasSize(5);
        assertConsistent(email);
    }

    @Test
    @DisplayName("ADR-31: make-default racing the delete of that Address: one default or none, never a deleted default")
    void makeDefaultRacingDelete() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        created(t, "First", false);
        String target = created(t, "Target", false);
        List<Integer> s = RaceSupport.raceAll(List.of(
                call(auth(post(BASE + "/" + target + "/make-default"), t)),
                call(auth(delete(BASE + "/" + target), t))));
        assertThat(s.get(1)).isEqualTo(204);
        assertThat(s.get(0)).isIn(204, 404);
        assertThat(rows(email)).hasSize(1);
        assertConsistent(email);
    }

    @Test
    @DisplayName("ADR-32: delete of the default racing a create: the default passes to a surviving Address")
    void deleteDefaultRacingCreate() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String first = created(t, "First", false);
        List<Integer> s =
                RaceSupport.raceAll(List.of(call(auth(delete(BASE + "/" + first), t)), create(t, "New", false)));
        assertThat(s).containsExactly(204, 201);
        assertThat(rows(email)).hasSize(1);
        assertConsistent(email);
    }

    @Test
    @DisplayName("ADR-33: delete of the default racing the delete of another Address leaves one default")
    void deleteDefaultRacingDeleteOther() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String def = created(t, "Default", false);
        String other = created(t, "Other", false);
        created(t, "Third", false);
        List<Integer> s = RaceSupport.raceAll(
                List.of(call(auth(delete(BASE + "/" + def), t)), call(auth(delete(BASE + "/" + other), t))));
        assertThat(s).containsExactly(204, 204);
        assertThat(rows(email)).hasSize(1);
        assertConsistent(email);
    }

    @Test
    @DisplayName("ADR-34: two deletes of one Address give one 204 and one 404; two different deletes both succeed")
    void twoDeletes() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String a = created(t, "A", false);
        String b = created(t, "B", false);
        created(t, "C", false);
        List<Integer> same = RaceSupport.raceAll(
                List.of(call(auth(delete(BASE + "/" + a), t)), call(auth(delete(BASE + "/" + a), t))));
        assertThat(same).containsExactlyInAnyOrder(204, 404);
        assertThat(rows(email)).hasSize(2);
        assertConsistent(email);
        String c = Objects.requireNonNull(rows(email).stream()
                        .filter(r -> !b.equals(r.get("id")))
                        .findFirst()
                        .orElseThrow()
                        .get("id"))
                .toString();
        List<Integer> different = RaceSupport.raceAll(
                List.of(call(auth(delete(BASE + "/" + b), t)), call(auth(delete(BASE + "/" + c), t))));
        assertThat(different).containsExactly(204, 204);
        assertThat(rows(email)).isEmpty();
        assertConsistent(email);
    }

    @Test
    @DisplayName("ADR-35: an update racing the delete of the Address never brings the Address back")
    void updateRacingDelete() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        created(t, "Keep", false);
        String target = created(t, "Target", false);
        List<Integer> s = RaceSupport.raceAll(List.of(
                call(auth(put(BASE + "/" + target), t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Renamed", false))),
                call(auth(delete(BASE + "/" + target), t))));
        assertThat(s.get(0)).isIn(200, 404);
        assertThat(s.get(1)).isEqualTo(204);
        assertThat(rows(email)).extracting(r -> r.get("id")).doesNotContain(target);
        assertConsistent(email);
    }

    @Test
    @DisplayName(
            "ADR-36: an update racing make-default on the same Address succeeds both, with one default and no version failure")
    void updateRacingMakeDefault() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        created(t, "First", false);
        String target = created(t, "Target", false);
        List<Integer> s = RaceSupport.raceAll(List.of(
                call(auth(put(BASE + "/" + target), t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Renamed", false))),
                call(auth(post(BASE + "/" + target + "/make-default"), t))));
        assertThat(s).containsExactly(200, 204);
        assertThat(rows(email))
                .filteredOn(r -> target.equals(r.get("id")))
                .singleElement()
                .satisfies(r -> {
                    assertThat(r.get("recipient_name")).isEqualTo("Renamed");
                    assertThat(r.get("is_default")).isEqualTo(true);
                });
        assertConsistent(email);
    }

    @Test
    @DisplayName("ADR-50: a failure while the default moves leaves the old default in place")
    void failureWhileMakingDefault() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String first = created(t, "First", false);
        String second = created(t, "Second", false);
        doThrow(new IllegalStateException("fault after the old default was cleared"))
                .when(addressRepository)
                .flush();
        int status = call(auth(post(BASE + "/" + second + "/make-default"), t)).call();
        org.mockito.Mockito.reset(addressRepository);
        assertThat(status).isEqualTo(500);
        assertThat(rows(email))
                .filteredOn(r -> Boolean.TRUE.equals(r.get("is_default")))
                .extracting(r -> r.get("id"))
                .containsExactly(first);
        assertConsistent(email);
    }

    @Test
    @DisplayName("ADR-51: a failure while the default is promoted after a delete keeps the Address and the default")
    void failureWhileDeletingTheDefault() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String first = created(t, "First", false);
        created(t, "Second", false);
        doThrow(new IllegalStateException("fault before the promotion"))
                .when(addressRepository)
                .findNewestOf(any());
        int status = call(auth(delete(BASE + "/" + first), t)).call();
        org.mockito.Mockito.reset(addressRepository);
        assertThat(status).isEqualTo(500);
        assertThat(rows(email)).hasSize(2);
        assertThat(rows(email))
                .filteredOn(r -> Boolean.TRUE.equals(r.get("is_default")))
                .extracting(r -> r.get("id"))
                .containsExactly(first);
        assertConsistent(email);
    }

    @Test
    @DisplayName("ADR-52: a failure while a default create saves leaves the old default and no new row")
    void failureWhileCreatingADefault() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String first = created(t, "First", false);
        doThrow(new IllegalStateException("fault at save"))
                .when(addressRepository)
                .save(any());
        int status = create(t, "New", true).call();
        org.mockito.Mockito.reset(addressRepository);
        assertThat(status).isEqualTo(500);
        assertThat(rows(email)).hasSize(1);
        assertThat(rows(email).get(0)).containsEntry("id", first).containsEntry("is_default", true);
    }
}
