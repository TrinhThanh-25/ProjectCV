package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Reading, editing and deleting an Address, with default promotion (addresses issue 02). */
@IntegrationTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AddressDetailIT {

    private static final String LINE = "12 Nguyen Hue, Ben Nghe, District 1, Ho Chi Minh City";
    private static final String BASE = "/api/v1/me/addresses/";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;

    AddressDetailIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
    }

    private static String json(String recipientName, String phone, String line) {
        return """
                {"recipientName":"%s","phone":"%s","line":"%s"}""".formatted(recipientName, phone, line);
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, Tokens tokens) {
        return request.header(HttpHeaders.AUTHORIZATION, tokens.bearer());
    }

    private static MockHttpServletRequestBuilder edit(Tokens tokens, String id, String body) {
        return auth(put(BASE + id), tokens)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private String created(Tokens tokens, String name, String line) throws Exception {
        String body = mvc.perform(auth(post("/api/v1/me/addresses"), tokens)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(name, "0901234567", line)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    @Test
    @DisplayName("An Address can be read, then edited with a full replace, and a bad edit is refused")
    void getsAndEdits() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);
        String id = created(tokens, "An Nguyen", LINE);

        // when read
        mvc.perform(auth(get(BASE + id), tokens))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.recipientName").value("An Nguyen"))
                .andExpect(jsonPath("$.isDefault").value(true))
                .andExpect(jsonPath("$.userId").doesNotExist());

        // when edited, with the fields trimmed and the default untouched
        mvc.perform(edit(tokens, id, json("  Binh Tran ", "0912345678", LINE + " Updated")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.recipientName").value("Binh Tran"))
                .andExpect(jsonPath("$.phone").value("0912345678"))
                .andExpect(jsonPath("$.line").value(LINE + " Updated"))
                .andExpect(jsonPath("$.isDefault").value(true));
        mvc.perform(auth(get(BASE + id), tokens))
                .andExpect(jsonPath("$.recipientName").value("Binh Tran"));

        // when the edit is invalid, then 400 and nothing changes
        mvc.perform(edit(tokens, id, json("Binh Tran", "123", LINE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(auth(get(BASE + id), tokens)).andExpect(jsonPath("$.phone").value("0912345678"));
    }

    @Test
    @DisplayName("Deleting the default promotes the newest remaining Address")
    void deletingDefaultPromotesNewest() throws Exception {
        // given three Addresses, the first being the default
        Tokens tokens = AuthSupport.registerMobile(mvc);
        String first = created(tokens, "First", LINE + " 1");
        String second = created(tokens, "Second", LINE + " 2");
        String third = created(tokens, "Third", LINE + " 3");

        // when the default is deleted
        mvc.perform(auth(delete(BASE + first), tokens)).andExpect(status().isNoContent());

        // then it is gone and the newest remaining one is the default
        mvc.perform(auth(get(BASE + first), tokens)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject(
                        "select count(*) from identity.addresses where id = ?::uuid", Integer.class, first))
                .as("a hard delete: the row is gone")
                .isZero();
        mvc.perform(auth(get("/api/v1/me/addresses"), tokens))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(third))
                .andExpect(jsonPath("$[0].isDefault").value(true))
                .andExpect(jsonPath("$[1].id").value(second))
                .andExpect(jsonPath("$[1].isDefault").value(false));
    }

    @Test
    @DisplayName("Deleting a non-default Address leaves the default alone")
    void deletingNonDefaultKeepsDefault() throws Exception {
        Tokens tokens = AuthSupport.registerMobile(mvc);
        String first = created(tokens, "First", LINE + " 1");
        String second = created(tokens, "Second", LINE + " 2");

        mvc.perform(auth(delete(BASE + second), tokens)).andExpect(status().isNoContent());

        mvc.perform(auth(get("/api/v1/me/addresses"), tokens))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[0].isDefault").value(true));
    }

    @Test
    @DisplayName("Deleting the last Address leaves the list empty, and a new one is the default again")
    void deletingLastLeavesNone() throws Exception {
        Tokens tokens = AuthSupport.registerMobile(mvc);
        String only = created(tokens, "Only", LINE);

        mvc.perform(auth(delete(BASE + only), tokens)).andExpect(status().isNoContent());

        mvc.perform(auth(get("/api/v1/me/addresses"), tokens))
                .andExpect(jsonPath("$.length()").value(0));
        String next = created(tokens, "Next", LINE + " N");
        mvc.perform(auth(get(BASE + next), tokens))
                .andExpect(jsonPath("$.isDefault").value(true));
    }

    @Test
    @DisplayName("An unknown ID is 404 USER_ADDRESS_NOT_FOUND on get, edit and delete")
    void unknownIdIsNotFound() throws Exception {
        Tokens tokens = AuthSupport.registerMobile(mvc);
        String unknown = UUID.randomUUID().toString();

        mvc.perform(auth(get(BASE + unknown), tokens))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_ADDRESS_NOT_FOUND"));
        mvc.perform(edit(tokens, unknown, json("An", "0901234567", LINE)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_ADDRESS_NOT_FOUND"));
        mvc.perform(auth(delete(BASE + unknown), tokens))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_ADDRESS_NOT_FOUND"));
    }

    @Test
    @DisplayName("Another User's Address is 404 on get, edit and delete, and stays unchanged")
    void anotherUsersAddressIsInvisible() throws Exception {
        // given
        Tokens owner = AuthSupport.registerMobile(mvc);
        Tokens other = AuthSupport.registerMobile(mvc);
        String id = created(owner, "Owner", LINE);

        // when / then
        mvc.perform(auth(get(BASE + id), other))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_ADDRESS_NOT_FOUND"));
        mvc.perform(edit(other, id, json("Intruder", "0909999999", LINE)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_ADDRESS_NOT_FOUND"));
        mvc.perform(auth(delete(BASE + id), other))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_ADDRESS_NOT_FOUND"));
        mvc.perform(auth(get(BASE + id), owner))
                .andExpect(jsonPath("$.recipientName").value("Owner"));
    }

    @Test
    @DisplayName("Every endpoint needs a signed-in caller")
    void needsAuthentication() throws Exception {
        String id = UUID.randomUUID().toString();
        mvc.perform(get(BASE + id)).andExpect(status().isUnauthorized());
        mvc.perform(put(BASE + id).contentType(MediaType.APPLICATION_JSON).content(json("An", "0901234567", LINE)))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete(BASE + id)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Editing an Address logs no address line and no unmasked phone number")
    void editLogsNoPersonalData(CapturedOutput output) throws Exception {
        Tokens tokens = AuthSupport.registerMobile(mvc);
        String id = created(tokens, "Log Probe", LINE);
        String line = "Hidden Alley 77, Secret Ward, Unknown District";

        mvc.perform(edit(tokens, id, json("Log Probe", "0977665544", line))).andExpect(status().isOk());

        assertThat(output.getAll()).doesNotContain(line).doesNotContain("0977665544");
    }
}
