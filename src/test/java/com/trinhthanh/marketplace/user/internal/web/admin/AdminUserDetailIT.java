package com.trinhthanh.marketplace.user.internal.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** One User's detail for an Admin (admin user management, issue 04). */
@IntegrationTest
@AutoConfigureMockMvc
class AdminUserDetailIT {

    private final MockMvc mvc;
    private final TestClock clock;
    private final IdentityDb db;

    AdminUserDetailIT(MockMvc mvc, TestClock clock, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.clock = clock;
        this.db = new IdentityDb(jdbc);
    }

    private Tokens admin() throws Exception {
        return AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
    }

    private ResultActions detail(Tokens caller, String id) throws Exception {
        return mvc.perform(get("/api/v1/admin/users/" + id).header(HttpHeaders.AUTHORIZATION, caller.bearer()));
    }

    private String registered(String email) throws Exception {
        AuthSupport.register(mvc, email, true);
        return db.userId(email);
    }

    @Test
    @DisplayName("An ACTIVE User with no lockout shows the row fields, and null Suspension and lockout")
    void activeUser() throws Exception {
        Tokens admin = admin();
        String email = AuthSupport.newEmail();
        String id = registered(email);

        detail(admin, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.displayName").isString())
                .andExpect(jsonPath("$.roles[0]").value("BUYER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.createdAt").isString())
                .andExpect(jsonPath("$.suspendedAt").isEmpty())
                .andExpect(jsonPath("$.suspensionReason").isEmpty())
                .andExpect(jsonPath("$.loginLockedUntil").isEmpty())
                .andExpect(jsonPath("$.lastActiveAt").value(TestInfrastructure.NOW.toString()))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("A suspended User shows the time and reason, and after Reinstatement both are null again")
    void suspensionShownThenCleared() throws Exception {
        Tokens admin = admin();
        String id = registered(AuthSupport.newEmail());
        mvc.perform(post("/api/v1/admin/users/" + id + "/suspend")
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Spam listings\"}"))
                .andExpect(status().isNoContent());

        detail(admin, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.suspendedAt").value(TestInfrastructure.NOW.toString()))
                .andExpect(jsonPath("$.suspensionReason").value("Spam listings"));

        mvc.perform(post("/api/v1/admin/users/" + id + "/reinstate").header(HttpHeaders.AUTHORIZATION, admin.bearer()))
                .andExpect(status().isNoContent());

        detail(admin, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.suspendedAt").isEmpty())
                .andExpect(jsonPath("$.suspensionReason").isEmpty());
    }

    @Test
    @DisplayName("A locked User shows loginLockedUntil, and once the clock passes it, null")
    void lockoutShownOnlyWhileActive() throws Exception {
        Tokens admin = admin();
        String email = AuthSupport.newEmail();
        String id = registered(email);
        Instant until = TestInfrastructure.NOW.plus(Duration.ofMinutes(15));
        db.lockUntil(email, until);

        detail(admin, id).andExpect(jsonPath("$.loginLockedUntil").value(until.toString()));

        clock.advance(Duration.ofMinutes(15).plusSeconds(1));

        detail(admin, id).andExpect(jsonPath("$.loginLockedUntil").isEmpty());
    }

    @Test
    @DisplayName("lastActiveAt moves with a refresh")
    void lastActiveMovesWithRefresh() throws Exception {
        Tokens admin = admin();
        String email = AuthSupport.newEmail();
        Tokens user = AuthSupport.register(mvc, email, true);
        String id = db.userId(email);
        detail(admin, id).andExpect(jsonPath("$.lastActiveAt").value(TestInfrastructure.NOW.toString()));

        clock.advance(Duration.ofMinutes(5));
        mvc.perform(AuthSupport.mobileRefresh(user.refreshToken())).andExpect(status().isOk());

        detail(admin, id)
                .andExpect(jsonPath("$.lastActiveAt")
                        .value(TestInfrastructure.NOW
                                .plus(Duration.ofMinutes(5))
                                .toString()));
    }

    @Test
    @DisplayName("A User with no stored Session has a null lastActiveAt")
    void noSessions() throws Exception {
        Tokens admin = admin();
        String email = AuthSupport.newEmail();
        String id = db.insertUser(email);

        detail(admin, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastActiveAt").isEmpty());
    }

    @Test
    @DisplayName("An unknown ID is 404 USER_NOT_FOUND")
    void unknownId() throws Exception {
        Tokens admin = admin();

        detail(admin, UUID.randomUUID().toString())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    @DisplayName("A BUYER and a SELLER get 403 ACCESS_DENIED, and an anonymous caller gets 401")
    void accessControl() throws Exception {
        String id = registered(AuthSupport.newEmail());
        Tokens buyer = AuthSupport.registerMobile(mvc);
        String sellerEmail = AuthSupport.newEmail();
        AuthSupport.register(mvc, sellerEmail, true);
        db.grantRole(sellerEmail, "SELLER");
        Tokens seller = AuthSupport.loginMobile(mvc, sellerEmail, AuthSupport.PASSWORD);
        for (Tokens caller : List.of(buyer, seller)) {
            detail(caller, id)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
        mvc.perform(get("/api/v1/admin/users/" + id))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        assertThat(id).isNotBlank();
    }
}
