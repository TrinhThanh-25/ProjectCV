package com.example.demo.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.enums.PermissionName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class AddressControllerIT extends ApiIntegrationSupport {

    @Test
    void createAddress_shouldCommitNewDefaultAndClearPreviousDefault() throws Exception {
        Long user = identities.user(PermissionName.ADDRESS_MANAGE);
        Long previous = users.address(user, true);

        mvc.perform(
            withCsrf(post("/api/me/addresses")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(addressRequest()))
        )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.recipientName").value("Recipient"))
            .andExpect(jsonPath("$.isDefault").value(true));

        assertThat(
            jdbc.queryForObject(
                "SELECT is_default FROM addresses WHERE id=?",
                Boolean.class,
                previous
            )
        ).isFalse();
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM addresses WHERE user_id=? AND is_default",
                Integer.class,
                user
            )
        ).isEqualTo(1);
    }

    @Test
    void getAddresses_shouldReturnOnlyAuthenticatedUsersAddresses() throws Exception {
        Long owner = users.user();
        users.address(owner, true);
        Long user = identities.user(PermissionName.ADDRESS_MANAGE);
        Long address = users.address(user, true);

        mvc.perform(get("/api/me/addresses").cookie(accessToken(user)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(address));
    }

    @Test
    void getAddress_shouldReturnOwnedAddress() throws Exception {
        Long user = identities.user(PermissionName.ADDRESS_MANAGE);
        Long address = users.address(user, true);

        mvc.perform(get("/api/me/addresses/{id}", address).cookie(accessToken(user)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(address));
    }

    @Test
    void updateAddress_shouldCommitBoundFields() throws Exception {
        Long user = identities.user(PermissionName.ADDRESS_MANAGE);
        Long address = users.address(user, true);

        mvc.perform(
            withCsrf(put("/api/me/addresses/{id}", address)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(addressRequest()))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.addressText").value("Updated street"));

        assertThat(
            jdbc.queryForObject(
                "SELECT address_text FROM addresses WHERE id=?",
                String.class,
                address
            )
        ).isEqualTo("Updated street");
    }

    @Test
    void deleteAddress_shouldCommitRemoval() throws Exception {
        Long user = identities.user(PermissionName.ADDRESS_MANAGE);
        Long address = users.address(user, false);

        mvc.perform(
            withCsrf(delete("/api/me/addresses/{id}", address)).cookie(accessToken(user))
        ).andExpect(status().isNoContent());

        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM addresses WHERE id=?", Integer.class, address)
        ).isZero();
    }

    @ParameterizedTest(name = "{0} foreign address")
    @ValueSource(strings = { "GET", "PUT", "DELETE" })
    void addressEndpoint_shouldReturnNotFoundAndPreserveData_whenAddressBelongsToAnotherUser(
        String method
    ) throws Exception {
        Long owner = users.user();
        Long address = users.address(owner, true);
        Long caller = identities.user(PermissionName.ADDRESS_MANAGE);

        mvc.perform(
            withCsrf(request(HttpMethod.valueOf(method), "/api/me/addresses/{id}", address))
                .cookie(accessToken(caller))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(addressRequest()))
        ).andExpect(status().isNotFound());

        assertThat(
            jdbc.queryForObject("SELECT user_id FROM addresses WHERE id=?", Long.class, address)
        ).isEqualTo(owner);
    }

    @Test
    void createAddress_shouldRejectInvalidBodyWithoutPersisting() throws Exception {
        Long user = identities.user(PermissionName.ADDRESS_MANAGE);
        AddressRequest request = addressRequest();
        request.setRecipientName(" ");

        mvc.perform(
            withCsrf(post("/api/me/addresses")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM addresses", Integer.class)).isZero();
    }

    @Test
    void updateAddress_shouldPreserveDefaultFlag_whenRequestFlagIsNull() throws Exception {
        Long userId = identities.user(PermissionName.ADDRESS_MANAGE);
        Long addressId = users.address(userId, true);
        AddressRequest request = addressRequest();
        request.setIsDefault(null);

        mvc.perform(withCsrf(put("/api/me/addresses/{id}", addressId)).header("Idempotency-Key", java.util.UUID.randomUUID().toString()).cookie(accessToken(userId))
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isDefault").value(true));

        assertThat(jdbc.queryForObject("SELECT is_default FROM addresses WHERE id=?", Boolean.class, addressId))
            .isTrue();
    }

    private AddressRequest addressRequest() {
        AddressRequest request = new AddressRequest();
        request.setRecipientName("Recipient");
        request.setRecipientPhone("0901234567");
        request.setAddressText("Updated street");
        request.setIsDefault(true);
        return request;
    }
}
