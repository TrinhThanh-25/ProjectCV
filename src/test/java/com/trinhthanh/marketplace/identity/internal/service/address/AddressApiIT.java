package com.trinhthanh.marketplace.identity.internal.service.address;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.identity.AddressApi;
import com.trinhthanh.marketplace.identity.AddressCopy;
import com.trinhthanh.marketplace.shared.id.AddressId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The Address lookup that checkout uses (addresses issue 05), called at the module's public boundary. */
@IntegrationTest
@AutoConfigureMockMvc
class AddressApiIT {

    private static final String LINE = "12 Nguyen Hue, Ben Nghe, District 1, Ho Chi Minh City";

    private final MockMvc mvc;
    private final AddressApi addressApi;
    private final IdentityDb db;

    AddressApiIT(MockMvc mvc, AddressApi addressApi, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.addressApi = addressApi;
        this.db = new IdentityDb(jdbc);
    }

    private String create(Tokens tokens) throws Exception {
        String body = mvc.perform(post("/api/v1/me/addresses")
                        .header(HttpHeaders.AUTHORIZATION, tokens.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientName\":\"An\",\"phone\":\"0901234567\",\"line\":\"" + LINE + "\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private UserId idOf(String email) {
        return new UserId(UUID.fromString(db.userId(email)));
    }

    @Test
    @DisplayName("The owner gets the Address's recipient name, phone and line")
    void ownerGetsFields() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String id = create(AuthSupport.register(mvc, email, true));

        // when / then
        assertThat(addressApi.find(idOf(email), new AddressId(UUID.fromString(id))))
                .contains(new AddressCopy("An", "0901234567", LINE));
    }

    @Test
    @DisplayName("Another User gets empty for an Address that is not theirs")
    void otherUserGetsEmpty() throws Exception {
        // given
        String id = create(AuthSupport.registerMobile(mvc));
        String otherEmail = AuthSupport.newEmail();
        AuthSupport.register(mvc, otherEmail, true);

        // when / then
        assertThat(addressApi.find(idOf(otherEmail), new AddressId(UUID.fromString(id))))
                .isEmpty();
    }

    @Test
    @DisplayName("An unknown ID gets empty")
    void unknownIdGetsEmpty() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when / then
        assertThat(addressApi.find(idOf(email), new AddressId(UUID.randomUUID())))
                .isEmpty();
    }
}
