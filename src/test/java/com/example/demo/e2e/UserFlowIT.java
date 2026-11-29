package com.example.demo.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.config.EndToEndIntegrationSupport;
import com.example.demo.config.FlowHttpClient;
import com.example.demo.user.dto.request.UserRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class UserFlowIT extends EndToEndIntegrationSupport {

    @Test
    void accountLifecycle_shouldPersistProfileAddressesAndNewCredentialsAcrossLoginSessions()
        throws Exception {
        // Register and verify the automatically created cart.
        FlowHttpClient browser = browser();
        Long user = register(browser, "flow-user");
        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM carts WHERE user_id=?", Integer.class, user)
        ).isEqualTo(1);

        // Update profile.
        UserRequest profile = profile("flow-user-updated", "flow-user@example.test");
        JsonNode updated = json(browser.put("/api/me", profile), 200);
        assertThat(updated.get("id").asLong()).isEqualTo(user);
        assertThat(updated.get("displayName").asText()).isEqualTo("Updated flow profile");
        // Check public profile privacy.
        JsonNode publicProfile = json(browser.get("/api/users/" + user), 200);
        assertThat(publicProfile.get("username").asText()).isEqualTo(profile.getUsername());
        assertThat(publicProfile.has("email")).isFalse();
        assertThat(publicProfile.has("password")).isFalse();

        // Add addresses and check the latest default address.
        Long firstAddress = createAddress(browser, "First street");
        Long secondAddress = createAddress(browser, "Second street");
        assertThat(
            json(browser.get("/api/me/addresses/" + firstAddress), 200)
                .get("isDefault")
                .asBoolean()
        ).isFalse();
        // Update the default address.
        json(
            browser.put(
                "/api/me/addresses/" + firstAddress,
                addressRequest("Updated first street", true)
            ),
            200
        );
        assertThat(
            json(browser.get("/api/me/addresses/" + secondAddress), 200)
                .get("isDefault")
                .asBoolean()
        ).isFalse();
        // Delete the unused address.
        assertThat(browser.delete("/api/me/addresses/" + secondAddress).statusCode()).isEqualTo(
            204
        );

        // Change password.
        ChangePasswordRequest password = new ChangePasswordRequest();
        password.setCurrentPassword(PASSWORD);
        password.setNewPassword("NewPassword123!");
        assertThat(browser.put("/api/auth/password", password, "change-password").statusCode()).isEqualTo(204);
        // Logout and check that the browser is no longer authenticated.
        HttpResponse<String> logout = browser.post("/api/auth/logout", null);
        assertThat(logout.statusCode()).isEqualTo(204);
        assertThat(String.join(";", logout.headers().allValues("Set-Cookie"))).contains(
            "Max-Age=0"
        );
        assertThat(browser.get("/api/me").statusCode()).isEqualTo(401);

        // Reject login with the old password.
        assertThat(
            browser
                .post("/api/auth/login", loginRequest(profile.getUsername(), PASSWORD))
                .statusCode()
        ).isEqualTo(401);
        assertThat(browser.get("/api/me").statusCode()).isEqualTo(401);
        // Login with the new password.
        assertThat(
            browser
                .post(
                    "/api/auth/login",
                    loginRequest(profile.getUsername(), password.getNewPassword())
                )
                .statusCode()
        ).isEqualTo(204);
        // Verify profile, addresses and permissions survived the new login.
        JsonNode reloaded = json(browser.get("/api/me"), 200);
        assertThat(reloaded.get("id").asLong()).isEqualTo(user);
        assertThat(reloaded.get("email").asText()).isEqualTo(profile.getEmail());
        JsonNode addresses = json(browser.get("/api/me/addresses"), 200);
        assertThat(addresses.size()).isEqualTo(1);
        assertThat(addresses.get(0).get("id").asLong()).isEqualTo(firstAddress);
        assertThat(addresses.get(0).get("addressText").asText()).isEqualTo("Updated first street");
        assertThat(addresses.get(0).get("isDefault").asBoolean()).isTrue();
        assertThat(json(browser.get("/api/me/roles"), 200).toString()).contains(
            "PROFILE_MANAGE",
            "ADDRESS_MANAGE"
        );
        // Verify committed account data.
        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE id=?", Integer.class, user)
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM addresses WHERE user_id=?",
                Integer.class,
                user
            )
        ).isEqualTo(1);
        // Logout again.
        assertThat(browser.post("/api/auth/logout", null).statusCode()).isEqualTo(204);
        assertThat(browser.get("/api/me").statusCode()).isEqualTo(401);
    }

    @Test
    void accountIsolation_shouldRejectForeignAddressAccessAndDuplicateEmailWithoutChangingEitherAccount()
        throws Exception {
        // Register two users with separate browser cookies.
        FlowHttpClient ownerBrowser = browser();
        FlowHttpClient otherBrowser = browser();
        Long owner = register(ownerBrowser, "address-owner");
        Long other = register(otherBrowser, "other-user");
        // Set up the owner's profile and address.
        UserRequest ownerProfile = profile("address-owner", "owner@example.test");
        json(ownerBrowser.put("/api/me", ownerProfile), 200);
        Long address = createAddress(ownerBrowser, "Private owner street");

        // Check that the other user only sees their own account data.
        assertThat(json(otherBrowser.get("/api/me"), 200).get("id").asLong()).isEqualTo(other);
        assertThat(json(otherBrowser.get("/api/me/addresses"), 200).isEmpty()).isTrue();
        // Reject reading, updating and deleting another user's address.
        assertThat(otherBrowser.get("/api/me/addresses/" + address).statusCode()).isEqualTo(404);
        assertThat(
            otherBrowser
                .put("/api/me/addresses/" + address, addressRequest("Foreign change", true))
                .statusCode()
        ).isEqualTo(404);
        assertThat(otherBrowser.delete("/api/me/addresses/" + address).statusCode()).isEqualTo(404);

        // Reject updating the other account with an email already in use.
        UserRequest duplicate = profile("other-updated", ownerProfile.getEmail());
        JsonNode conflict = json(otherBrowser.put("/api/me", duplicate), 409);
        assertThat(conflict.get("path").asText()).isEqualTo("/api/me");
        assertThat(json(otherBrowser.get("/api/me"), 200).get("username").asText()).isEqualTo(
            "other-user"
        );
        // Verify the owner's address and email remain unchanged.
        JsonNode ownedAddress = json(ownerBrowser.get("/api/me/addresses/" + address), 200);
        assertThat(ownedAddress.get("addressText").asText()).isEqualTo("Private owner street");
        assertThat(ownedAddress.get("userId").asLong()).isEqualTo(owner);
        assertThat(
            jdbc.queryForObject("SELECT user_id FROM addresses WHERE id=?", Long.class, address)
        ).isEqualTo(owner);
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email=?",
                Integer.class,
                ownerProfile.getEmail()
            )
        ).isEqualTo(1);
    }

    @Test
    void profileUpdate_shouldRequireCsrfDespiteAutomaticJwtCookieAndAllowValidRetry()
        throws Exception {
        // Register and prepare a profile update.
        FlowHttpClient browser = browser();
        Long user = register(browser, "csrf-user");
        UserRequest profile = profile("csrf-user-updated", "csrf-user@example.test");

        // Reject the update without a CSRF header, even with a JWT cookie.
        assertThat(browser.send("PUT", "/api/me", profile, false).statusCode()).isEqualTo(403);
        assertThat(json(browser.get("/api/me"), 200).get("username").asText()).isEqualTo(
            "csrf-user"
        );
        // Retry with a valid CSRF cookie and header.
        json(browser.put("/api/me", profile), 200);

        // Verify the successful update was committed.
        assertThat(json(browser.get("/api/me"), 200).get("username").asText()).isEqualTo(
            profile.getUsername()
        );
        assertThat(
            jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, user)
        ).isEqualTo(profile.getEmail());
    }

    private UserRequest profile(String username, String email) {
        UserRequest request = new UserRequest();
        request.setUsername(username);
        request.setEmail(email);
        request.setDisplayName("Updated flow profile");
        request.setPhoneNumber("0901234567");
        return request;
    }
}
