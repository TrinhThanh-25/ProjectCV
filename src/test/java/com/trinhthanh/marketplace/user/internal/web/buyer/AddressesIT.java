package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Saving and listing Addresses (addresses issue 01). */
@IntegrationTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AddressesIT {

    private static final String LINE = "12 Nguyen Hue, Ben Nghe, District 1, Ho Chi Minh City";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;

    AddressesIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
    }

    private static String json(String recipientName, String phone, String line) {
        return """
                {"recipientName":"%s","phone":"%s","line":"%s"}""".formatted(recipientName, phone, line);
    }

    private static MockHttpServletRequestBuilder create(Tokens tokens, String body) {
        return post("/api/v1/me/addresses")
                .header(HttpHeaders.AUTHORIZATION, tokens.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private String created(Tokens tokens, String name, String phone, String line) throws Exception {
        MockHttpServletResponse response = mvc.perform(create(tokens, json(name, phone, line)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse();
        return JsonPath.read(response.getContentAsString(), "$.id");
    }

    @Test
    @DisplayName("Create two Addresses, then the list shows the default first and the newest created after it")
    void createsAndLists() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when the first is created
        MockHttpServletResponse first = mvc.perform(create(tokens, json("An Nguyen", "0901234567", LINE)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recipientName").value("An Nguyen"))
                .andExpect(jsonPath("$.phone").value("0901234567"))
                .andExpect(jsonPath("$.line").value(LINE))
                .andExpect(jsonPath("$.isDefault").value(true))
                .andExpect(jsonPath("$.userId").doesNotExist())
                .andExpect(jsonPath("$.createdAt").doesNotExist())
                .andReturn()
                .getResponse();
        String firstId = JsonPath.read(first.getContentAsString(), "$.id");
        assertThat(first.getHeader(HttpHeaders.LOCATION)).isNull();

        // and the second
        mvc.perform(create(tokens, json("Binh Tran", "0912345678", LINE + " B")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isDefault").value(false));
        String secondId = created(tokens, "Chi Le", "0923456789", LINE + " C");

        // then the default is first, then the newest created
        mvc.perform(get("/api/v1/me/addresses").header(HttpHeaders.AUTHORIZATION, tokens.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(firstId))
                .andExpect(jsonPath("$[0].isDefault").value(true))
                .andExpect(jsonPath("$[1].id").value(secondId))
                .andExpect(jsonPath("$[1].isDefault").value(false))
                .andExpect(jsonPath("$[2].recipientName").value("Binh Tran"));
    }

    @Test
    @DisplayName("Fields are trimmed before they are checked and stored")
    void trimsFields() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(create(tokens, json("  An Nguyen  ", "0901234567", "  " + LINE + "  ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recipientName").value("An Nguyen"))
                .andExpect(jsonPath("$.line").value(LINE));
    }

    static Stream<Arguments> invalidBodies() {
        String twelve = "x".repeat(12);
        return Stream.of(
                Arguments.of("blank name", json("   ", "0901234567", twelve)),
                Arguments.of("name of 101", json("n".repeat(101), "0901234567", twelve)),
                Arguments.of("phone too short", json("An", "090123456", twelve)),
                Arguments.of("phone too long", json("An", "09012345678", twelve)),
                Arguments.of("phone not starting with 0", json("An", "1901234567", twelve)),
                Arguments.of("phone with a space", json("An", "090 123456", twelve)),
                Arguments.of("line of 11", json("An", "0901234567", "x".repeat(11))),
                Arguments.of("line of 11 after trimming", json("An", "0901234567", "  " + "x".repeat(11) + "  ")),
                Arguments.of("line of 256", json("An", "0901234567", "x".repeat(256))),
                Arguments.of("missing line", """
                        {"recipientName":"An","phone":"0901234567"}"""));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidBodies")
    @DisplayName("An invalid field returns 400 VALIDATION_FAILED")
    void rejectsInvalidFields(String ignored, String body) throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(create(tokens, body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("validBoundaries")
    @DisplayName("The edge values of every field are accepted")
    void acceptsBoundaries(String ignored, String body) throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(create(tokens, body)).andExpect(status().isCreated());
    }

    static Stream<Arguments> validBoundaries() {
        return Stream.of(
                Arguments.of("name of 1", json("A", "0901234567", "x".repeat(12))),
                Arguments.of("name of 100", json("n".repeat(100), "0901234567", "x".repeat(12))),
                Arguments.of("line of 255", json("An", "0901234567", "x".repeat(255))));
    }

    @Test
    @DisplayName("Listing Addresses needs a signed-in caller")
    void listNeedsAuthentication() throws Exception {
        // when / then
        mvc.perform(get("/api/v1/me/addresses"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    @DisplayName("Creating an Address needs a signed-in caller")
    void createNeedsAuthentication() throws Exception {
        // when / then
        mvc.perform(post("/api/v1/me/addresses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("An Nguyen", "0901234567", LINE)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    @DisplayName("Another User's Addresses never show in the list, and each User's first Address is their default")
    void listsOnlyOwn() throws Exception {
        // given two users with one Address each
        Tokens userA = AuthSupport.registerMobile(mvc);
        Tokens userB = AuthSupport.registerMobile(mvc);
        String idA = created(userA, "Owner A", "0901111111", LINE + " A");
        String idB = created(userB, "Owner B", "0902222222", LINE + " B");

        // when / then
        mvc.perform(get("/api/v1/me/addresses").header(HttpHeaders.AUTHORIZATION, userB.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(idB))
                .andExpect(jsonPath("$[0].isDefault").value(true));
        mvc.perform(get("/api/v1/me/addresses").header(HttpHeaders.AUTHORIZATION, userA.bearer()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(idA));
    }

    @Test
    @DisplayName("Creating an Address logs no address line and no unmasked phone number")
    void logsNoPersonalData(CapturedOutput output) throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        String line = "Secret Street 99, Hidden Ward, Unknown District";

        // when
        mvc.perform(create(tokens, json("Log Probe", "0987654321", line))).andExpect(status().isCreated());

        // then
        assertThat(output.getAll()).doesNotContain(line).doesNotContain("0987654321");
    }

    @Test
    @DisplayName("The database rejects a second default Address for one User")
    void databaseAllowsOneDefault() throws Exception {
        // given a user whose first Address is the default
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        created(tokens, "An", "0901234567", LINE);
        String userId = new IdentityDb(jdbc).userId(email);

        // when a second default row is inserted directly
        // then the partial unique index refuses it
        assertThatThrownBy(() -> jdbc.update(
                        "insert into identity.addresses (id, user_id, recipient_name, phone, line, is_default,"
                                + " created_at, updated_at, version) values (?::uuid, ?::uuid, 'B', '0901234567', ?,"
                                + " true, now(), now(), 0)",
                        UUID.randomUUID().toString(),
                        userId,
                        LINE))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("The list runs the same statements for 1 Address as for 6 (N+1 guard)")
    void listQueryCountDoesNotGrowWithRows() throws Exception {
        // given one User with 1 Address and another with 6
        Tokens one = AuthSupport.registerMobile(mvc);
        created(one, "An Nguyen", "0901234567", LINE);
        Tokens many = AuthSupport.registerMobile(mvc);
        for (int i = 0; i < 6; i++) {
            created(many, "Binh Tran", "0912345678", LINE + " " + i);
        }

        // when each list is read
        int forOne = QueryCounter.count(
                () -> mvc.perform(get("/api/v1/me/addresses").header(HttpHeaders.AUTHORIZATION, one.bearer()))
                        .andExpect(jsonPath("$.length()").value(1)));
        int forMany = QueryCounter.count(
                () -> mvc.perform(get("/api/v1/me/addresses").header(HttpHeaders.AUTHORIZATION, many.bearer()))
                        .andExpect(jsonPath("$.length()").value(6)));

        // then the statements do not depend on the number of rows
        assertThat(forMany).isEqualTo(forOne);
    }
}
