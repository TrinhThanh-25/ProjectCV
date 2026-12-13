package com.trinhthanh.marketplace.identity.internal.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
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
        // given
        Tokens admin = admin();
        String email = AuthSupport.newEmail();
        String id = registered(email);

        // when / then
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

    private void suspend(Tokens admin, String id) throws Exception {
        mvc.perform(post("/api/v1/admin/users/" + id + "/suspend")
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Spam listings\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("A suspended User shows the time and reason")
    void suspensionIsShown() throws Exception {
        // given
        Tokens admin = admin();
        String id = registered(AuthSupport.newEmail());

        // when
        suspend(admin, id);

        // then
        detail(admin, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.suspendedAt").value(TestInfrastructure.NOW.toString()))
                .andExpect(jsonPath("$.suspensionReason").value("Spam listings"));
    }

    @Test
    @DisplayName("After Reinstatement the time and reason are null again")
    void reinstatementClearsTheSuspension() throws Exception {
        // given
        Tokens admin = admin();
        String id = registered(AuthSupport.newEmail());
        suspend(admin, id);

        // when
        mvc.perform(post("/api/v1/admin/users/" + id + "/reinstate").header(HttpHeaders.AUTHORIZATION, admin.bearer()))
                .andExpect(status().isNoContent());

        // then
        detail(admin, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.suspendedAt").isEmpty())
                .andExpect(jsonPath("$.suspensionReason").isEmpty());
    }

    @Test
    @DisplayName("A locked User shows loginLockedUntil")
    void lockoutIsShown() throws Exception {
        // given
        Tokens admin = admin();
        String email = AuthSupport.newEmail();
        String id = registered(email);
        Instant until = TestInfrastructure.NOW.plus(Duration.ofMinutes(15));
        db.lockUntil(email, until);

        // when / then
        detail(admin, id).andExpect(jsonPath("$.loginLockedUntil").value(until.toString()));
    }

    @Test
    @DisplayName("Once the clock passes the lockout, loginLockedUntil is null")
    void lockoutIsNullOnceItHasPassed() throws Exception {
        // given
        Tokens admin = admin();
        String email = AuthSupport.newEmail();
        String id = registered(email);
        db.lockUntil(email, TestInfrastructure.NOW.plus(Duration.ofMinutes(15)));

        // when
        clock.advance(Duration.ofMinutes(15).plusSeconds(1));

        // then
        detail(admin, id).andExpect(jsonPath("$.loginLockedUntil").isEmpty());
    }

    @Test
    @DisplayName("lastActiveAt moves with a refresh")
    void lastActiveMovesWithRefresh() throws Exception {
        // given
        Tokens admin = admin();
        String email = AuthSupport.newEmail();
        Tokens user = AuthSupport.register(mvc, email, true);
        String id = db.userId(email);
        detail(admin, id).andExpect(jsonPath("$.lastActiveAt").value(TestInfrastructure.NOW.toString()));
        clock.advance(Duration.ofMinutes(5));

        // when
        mvc.perform(AuthSupport.mobileRefresh(user.refreshToken())).andExpect(status().isOk());

        // then
        detail(admin, id)
                .andExpect(jsonPath("$.lastActiveAt")
                        .value(TestInfrastructure.NOW
                                .plus(Duration.ofMinutes(5))
                                .toString()));
    }

    @Test
    @DisplayName("A User with no stored Session has a null lastActiveAt")
    void noSessions() throws Exception {
        // given
        Tokens admin = admin();
        String id = db.insertUser(AuthSupport.newEmail());

        // when / then
        detail(admin, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastActiveAt").isEmpty());
    }

    @Test
    @DisplayName("An unknown ID is 404 IDENTITY_USER_NOT_FOUND")
    void unknownId() throws Exception {
        // given
        Tokens admin = admin();

        // when / then
        detail(admin, UUID.randomUUID().toString())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("IDENTITY_USER_NOT_FOUND"));
    }

    @Test
    @DisplayName("A BUYER and a SELLER get 403 ACCESS_DENIED")
    void buyerAndSellerAreForbidden() throws Exception {
        // given
        String id = registered(AuthSupport.newEmail());
        Tokens buyer = AuthSupport.registerMobile(mvc);
        String sellerEmail = AuthSupport.newEmail();
        AuthSupport.register(mvc, sellerEmail, true);
        db.grantRole(sellerEmail, "SELLER");
        Tokens seller = AuthSupport.loginMobile(mvc, sellerEmail, AuthSupport.PASSWORD);

        // when / then
        for (Tokens caller : List.of(buyer, seller)) {
            detail(caller, id)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Test
    @DisplayName("An anonymous caller gets 401")
    void anonymousIsUnauthorized() throws Exception {
        // given
        String id = registered(AuthSupport.newEmail());

        // when / then
        mvc.perform(get("/api/v1/admin/users/" + id))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    @DisplayName("The detail runs the same statements for a User with 1 role as for one with 3 roles and 5 Sessions")
    void queryCountDoesNotGrowWithRows() throws Exception {
        // given
        Tokens admin = admin();
        String plain = AuthSupport.newEmail();
        String plainId = registered(plain);
        String busy = AuthSupport.newEmail();
        String busyId = registered(busy);
        db.grantRole(busy, "SELLER");
        db.grantRole(busy, "ADMIN");
        for (int i = 0; i < 4; i++) {
            AuthSupport.loginMobile(mvc, busy, AuthSupport.PASSWORD);
        }

        // when each detail is read
        int forPlain = QueryCounter.count(() -> detail(admin, plainId).andExpect(status().isOk()));
        int forBusy = QueryCounter.count(() -> detail(admin, busyId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles.length()").value(3)));

        // then the statements do not depend on the number of rows behind the User
        assertThat(forBusy).isEqualTo(forPlain);
    }

    @Test
    @DisplayName("An Admin sees the same avatar as the User's own Profile")
    void avatarMatchesTheUsersOwnProfile() throws Exception {
        // given
        Tokens admin = admin();
        String email = AuthSupport.newEmail();
        Tokens user = AuthSupport.register(mvc, email, true);
        UUID image = new ConfirmedImages(mvc).confirmedJpeg(user);
        mvc.perform(put("/api/v1/me/profile/avatar")
                        .header(HttpHeaders.AUTHORIZATION, user.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"imageId":"%s"}""".formatted(image)))
                .andExpect(status().isOk());
        String own = mvc.perform(get("/api/v1/me/profile").header(HttpHeaders.AUTHORIZATION, user.bearer()))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // when
        String seen = detail(admin, db.userId(email)).andReturn().getResponse().getContentAsString();

        // then
        Object ownAvatar = JsonPath.read(own, "$.avatar");
        assertThat(ownAvatar).isNotNull();
        assertThat(JsonPath.<Object>read(seen, "$.avatar")).isEqualTo(ownAvatar);
    }

    @Test
    @DisplayName("A User without an Avatar shows avatar null")
    void noAvatarIsNull() throws Exception {
        // given
        Tokens admin = admin();
        String id = registered(AuthSupport.newEmail());

        // when / then
        detail(admin, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar").value(org.hamcrest.Matchers.nullValue()));
    }
}
