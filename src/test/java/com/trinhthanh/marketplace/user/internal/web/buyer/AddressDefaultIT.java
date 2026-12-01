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
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Choosing the Default address (addresses issue 04). */
@IntegrationTest
@AutoConfigureMockMvc
class AddressDefaultIT {

    private static final String BASE = "/api/v1/me/addresses";
    private static final String LINE = "12 Nguyen Hue, Ben Nghe, District 1, Ho Chi Minh City";

    private final MockMvc mvc;
    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    AddressDefaultIT(MockMvc mvc, DataSource dataSource, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.dataSource = dataSource;
        this.jdbc = jdbc;
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, Tokens tokens) {
        return request.header(HttpHeaders.AUTHORIZATION, tokens.bearer());
    }

    private String created(Tokens tokens, String extra) throws Exception {
        String body = mvc.perform(auth(post(BASE), tokens)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientName\":\"An\",\"phone\":\"0901234567\",\"line\":\"" + LINE + "\"" + extra
                                + "}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private int makeDefault(Tokens tokens, String id) throws Exception {
        return mvc.perform(auth(post(BASE + "/" + id + "/make-default"), tokens))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private List<String> defaultIds(Tokens tokens) throws Exception {
        String json = mvc.perform(auth(get(BASE), tokens))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(json, "$[?(@.isDefault == true)].id");
    }

    @Test
    @DisplayName("Making the second Address the default, twice, leaves exactly one default and answers 204 both times")
    void makesDefaultIdempotently() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        created(tokens, "");
        String second = created(tokens, "");

        // when
        int once = makeDefault(tokens, second);
        int twice = makeDefault(tokens, second);

        // then
        assertThat(once).isEqualTo(204);
        assertThat(twice).isEqualTo(204);
        assertThat(defaultIds(tokens)).containsExactly(second);
    }

    @Test
    @DisplayName("Creating with isDefault false or absent leaves the default where it was")
    void createWithoutDefaultLeavesIt() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        String first = created(tokens, "");

        // when
        created(tokens, ",\"isDefault\":false");
        created(tokens, "");

        // then
        assertThat(defaultIds(tokens)).containsExactly(first);
    }

    @Test
    @DisplayName("Creating with isDefault true takes the default over")
    void createTakesDefaultOver() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        created(tokens, "");

        // when
        String second = created(tokens, ",\"isDefault\":true");

        // then
        assertThat(defaultIds(tokens)).containsExactly(second);
    }

    @Test
    @DisplayName("The first Address is the default even when isDefault is false")
    void firstIsDefaultRegardless() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when
        String first = created(tokens, ",\"isDefault\":false");

        // then
        assertThat(defaultIds(tokens)).containsExactly(first);
    }

    @Test
    @DisplayName("Two make-default calls on different Addresses, released together, leave exactly one default")
    void racingMakeDefaultLeavesOne() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        created(tokens, "");
        String second = created(tokens, "");
        String third = created(tokens, "");

        // when
        List<Integer> statuses = RaceSupport.raceAll(
                List.<Callable<Integer>>of(() -> makeDefault(tokens, second), () -> makeDefault(tokens, third)));

        // then
        assertThat(statuses).containsExactly(204, 204);

        assertThat(defaultIds(tokens)).hasSize(1);
    }

    @Test
    @DisplayName("Another User's Address answers 404 USER_ADDRESS_NOT_FOUND on make-default")
    void otherUsersAddressIsNotFound() throws Exception {
        // given
        Tokens owner = AuthSupport.registerMobile(mvc);
        Tokens other = AuthSupport.registerMobile(mvc);
        String id = created(owner, "");

        // when / then
        mvc.perform(auth(post(BASE + "/" + id + "/make-default"), other))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_ADDRESS_NOT_FOUND"));
    }

    @Test
    @DisplayName("An unknown Address answers 404 USER_ADDRESS_NOT_FOUND on make-default")
    void unknownAddressIsNotFound() throws Exception {
        // given
        Tokens owner = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(auth(post(BASE + "/" + UUID.randomUUID() + "/make-default"), owner))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_ADDRESS_NOT_FOUND"));
    }

    @Test
    @DisplayName("Make-default needs a signed-in caller")
    void makeDefaultNeedsAuthentication() throws Exception {
        // when / then
        mvc.perform(post(BASE + "/" + UUID.randomUUID() + "/make-default"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    @DisplayName("A make-default that meets the one-default index answers 409 USER_ADDRESS_DEFAULT_CONFLICT")
    void indexViolationIsAConflict() throws Exception {
        // given A (the default), B and C, and a writer that skips the User-row lock: it holds an open transaction
        // that moves the default from A to B
        Tokens tokens = AuthSupport.registerMobile(mvc);
        String a = created(tokens, "");
        String b = created(tokens, "");
        String c = created(tokens, "");
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try (Connection rogue = dataSource.getConnection()) {
            rogue.setAutoCommit(false);
            setDefault(rogue, a, false);
            setDefault(rogue, b, true);

            // when make-default on C clears A, it waits on the rogue's row lock; the rogue then commits
            Future<MockHttpServletResponse> call =
                    pool.submit(() -> mvc.perform(auth(post(BASE + "/" + c + "/make-default"), tokens))
                            .andReturn()
                            .getResponse());
            Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> waitingOnALock() > 0);
            rogue.commit();

            // then C cannot become a second default, and the answer is the user module's conflict
            MockHttpServletResponse response = call.get();
            assertThat(response.getStatus()).isEqualTo(409);
            assertThat(JsonPath.<String>read(response.getContentAsString(), "$.code"))
                    .isEqualTo("USER_ADDRESS_DEFAULT_CONFLICT");
        } finally {
            pool.shutdown();
        }
        assertThat(defaultIds(tokens)).containsExactly(b);
    }

    private static void setDefault(Connection connection, String id, boolean isDefault) throws Exception {
        try (PreparedStatement update =
                connection.prepareStatement("update identity.addresses set is_default = ? where id = ?::uuid")) {
            update.setBoolean(1, isDefault);
            update.setString(2, id);
            update.executeUpdate();
        }
    }

    private int waitingOnALock() {
        Integer waiting = jdbc.queryForObject(
                "select count(*) from pg_stat_activity where datname = current_database() and wait_event_type = 'Lock'",
                Integer.class);
        return waiting == null ? 0 : waiting;
    }
}
