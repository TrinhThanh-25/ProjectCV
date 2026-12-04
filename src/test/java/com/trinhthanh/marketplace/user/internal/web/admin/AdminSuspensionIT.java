package com.trinhthanh.marketplace.user.internal.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.user.UserReinstatedEvent;
import com.trinhthanh.marketplace.user.UserSuspendedEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Suspend and reinstate a User (admin user management, issue 01). */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class AdminSuspensionIT {

    private static final String REASON = "Selling counterfeit goods";

    private final MockMvc mvc;
    private final IdentityDb db;

    AdminSuspensionIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    private Tokens newAdmin() throws Exception {
        return AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
    }

    private static MockHttpServletRequestBuilder suspend(Tokens caller, String targetId, String body) {
        return post("/api/v1/admin/users/" + targetId + "/suspend")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static MockHttpServletRequestBuilder suspend(Tokens caller, String targetId) {
        return suspend(caller, targetId, "{\"reason\":\"" + REASON + "\"}");
    }

    private static MockHttpServletRequestBuilder reinstate(Tokens caller, String targetId) {
        return post("/api/v1/admin/users/" + targetId + "/reinstate")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private int refreshStatus(Tokens tokens) throws Exception {
        return mvc.perform(AuthSupport.mobileRefresh(tokens.refreshToken()))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("A suspend refuses the target's login with 403 and no reason, and their refresh fails")
    void suspendStopsLoginAndRefresh() throws Exception {
        // given
        Tokens admin = newAdmin();
        String email = AuthSupport.newEmail();
        Tokens target = AuthSupport.register(mvc, email, true);
        Tokens otherDevice = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);

        // when
        mvc.perform(suspend(admin, db.userId(email))).andExpect(status().isNoContent());

        // then
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER_ACCOUNT_SUSPENDED"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(REASON))));
        assertThat(db.sessionIds(email)).hasSize(2);
        assertThat(refreshStatus(target)).isEqualTo(401);
        assertThat(refreshStatus(otherDevice)).isEqualTo(401);
    }

    @Test
    @DisplayName("A suspended User's still-valid access token cannot change the password")
    void changePasswordIsRefused() throws Exception {
        // given
        Tokens admin = newAdmin();
        String email = AuthSupport.newEmail();
        Tokens target = AuthSupport.register(mvc, email, true);
        mvc.perform(suspend(admin, db.userId(email))).andExpect(status().isNoContent());

        // when / then
        mvc.perform(post("/api/v1/me/password")
                        .header(HttpHeaders.AUTHORIZATION, target.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + AuthSupport.PASSWORD
                                + "\",\"newPassword\":\"a new passphrase\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER_ACCOUNT_SUSPENDED"));
        mvc.perform(post("/api/v1/me/password")
                        .header(HttpHeaders.AUTHORIZATION, target.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong one\",\"newPassword\":\"a new passphrase\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("USER_CURRENT_PASSWORD_INCORRECT"));
    }

    @Test
    @DisplayName("A wrong password while suspended is the usual 401 and counts toward the lockout")
    void wrongPasswordWhileSuspended() throws Exception {
        // given
        Tokens admin = newAdmin();
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        mvc.perform(suspend(admin, db.userId(email))).andExpect(status().isNoContent());

        // when five wrong passwords
        for (int i = 0; i < 5; i++) {
            mvc.perform(AuthSupport.loginRequest(email, "wrong " + i + " password", true))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("USER_INVALID_CREDENTIALS"));
        }

        // then the account is locked, and the lockout answers before the status
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                .andExpect(status().is(423))
                .andExpect(jsonPath("$.code").value("USER_LOGIN_LOCKED"));
    }

    @Test
    @DisplayName("A reinstate lets the User log in again, and their old Sessions stay dead")
    void reinstateRestoresLogin() throws Exception {
        // given
        Tokens admin = newAdmin();
        String email = AuthSupport.newEmail();
        Tokens old = AuthSupport.register(mvc, email, true);
        mvc.perform(suspend(admin, db.userId(email))).andExpect(status().isNoContent());

        // when
        mvc.perform(reinstate(admin, db.userId(email))).andExpect(status().isNoContent());

        // then
        assertThat(db.accountStatus(email)).isEqualTo("ACTIVE");
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)).andExpect(status().isOk());
        assertThat(refreshStatus(old)).isEqualTo(401);
    }

    @Test
    @DisplayName("A reinstate leaves a Login lockout in place")
    void reinstateKeepsTheLockout() throws Exception {
        // given a suspended User who then locked their account with wrong passwords
        Tokens admin = newAdmin();
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        mvc.perform(suspend(admin, db.userId(email))).andExpect(status().isNoContent());
        for (int i = 0; i < 5; i++) {
            mvc.perform(AuthSupport.loginRequest(email, "wrong " + i + " password", true))
                    .andExpect(status().isUnauthorized());
        }

        // when
        mvc.perform(reinstate(admin, db.userId(email))).andExpect(status().isNoContent());

        // then the right password is still refused by the lockout
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                .andExpect(status().is(423))
                .andExpect(jsonPath("$.code").value("USER_LOGIN_LOCKED"));
    }

    @Test
    @DisplayName("An unknown User is 404, a repeat is 409, and an Admin target, even the caller, is 422")
    void refusals() throws Exception {
        // given
        Tokens admin = newAdmin();
        String adminEmail = AuthSupport.newEmail();
        Tokens otherAdmin = AuthSupport.registerAdmin(mvc, db, adminEmail);
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String id = db.userId(email);

        // when / then
        mvc.perform(suspend(admin, UUID.randomUUID().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        mvc.perform(reinstate(admin, UUID.randomUUID().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        mvc.perform(reinstate(admin, id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_NOT_SUSPENDED"));
        mvc.perform(suspend(admin, id)).andExpect(status().isNoContent());
        mvc.perform(suspend(admin, id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_ALREADY_SUSPENDED"));
        mvc.perform(suspend(admin, db.userId(adminEmail)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("USER_ADMIN_NOT_SUSPENDABLE"));
        mvc.perform(suspend(otherAdmin, db.userId(adminEmail)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("USER_ADMIN_NOT_SUSPENDABLE"));
        assertThat(db.accountStatus(adminEmail)).isEqualTo("ACTIVE");
        assertThat(refreshStatus(otherAdmin)).isEqualTo(200);
    }

    @Test
    @DisplayName("The reason must be 1 to 500 characters after trimming")
    void reasonValidation() throws Exception {
        // given
        Tokens admin = newAdmin();
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String id = db.userId(email);

        // when / then
        mvc.perform(suspend(admin, id, "{\"reason\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(suspend(admin, id, "{}")).andExpect(status().isBadRequest());
        mvc.perform(suspend(admin, id, "{\"reason\":\"" + "x".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(suspend(admin, id, "{\"reason\":\"  " + "x".repeat(500) + "  \"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("A BUYER and a SELLER get 403 ACCESS_DENIED, and an anonymous caller gets 401")
    void onlyAdminsMayCall() throws Exception {
        // given
        Tokens buyer = AuthSupport.registerMobile(mvc);
        String sellerEmail = AuthSupport.newEmail();
        AuthSupport.register(mvc, sellerEmail, true);
        db.grantRole(sellerEmail, "SELLER");
        Tokens seller = AuthSupport.loginMobile(mvc, sellerEmail, AuthSupport.PASSWORD);
        String id = UUID.randomUUID().toString();

        // when / then
        for (Tokens caller : List.of(buyer, seller)) {
            mvc.perform(suspend(caller, id))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
            mvc.perform(reinstate(caller, id))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
        mvc.perform(post("/api/v1/admin/users/" + id + "/suspend")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"x\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        mvc.perform(post("/api/v1/admin/users/" + id + "/reinstate"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    @DisplayName("Both events carry the User ID and the time, and no reason")
    void eventsArePublished(ApplicationEvents events) throws Exception {
        // given
        Tokens admin = newAdmin();
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        UserId id = new UserId(UUID.fromString(db.userId(email)));

        // when
        mvc.perform(suspend(admin, id.value().toString())).andExpect(status().isNoContent());
        mvc.perform(reinstate(admin, id.value().toString())).andExpect(status().isNoContent());

        // then
        assertThat(events.stream(UserSuspendedEvent.class).toList())
                .containsExactly(new UserSuspendedEvent(id, TestInfrastructure.NOW));
        assertThat(events.stream(UserReinstatedEvent.class).toList())
                .containsExactly(new UserReinstatedEvent(id, TestInfrastructure.NOW));
        assertThat(UserSuspendedEvent.class.getRecordComponents()).hasSize(2);
    }

    @RepeatedTest(5)
    @DisplayName("A suspend in parallel with refreshes of the target's Session leaves no working Refresh token")
    void suspendRacesRefresh() throws Exception {
        // given
        Tokens admin = newAdmin();
        String email = AuthSupport.newEmail();
        Tokens target = AuthSupport.register(mvc, email, true);
        int refreshes = 6;
        ExecutorService pool = Executors.newFixedThreadPool(refreshes + 1);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();

        // when one suspend and several refreshes of the same token race, each refresh handing its new token on
        Callable<String> suspendCall = () -> {
            go.await();
            mvc.perform(suspend(admin, db.userId(email))).andExpect(status().isNoContent());
            return null;
        };
        results.add(pool.submit(suspendCall));
        for (int i = 0; i < refreshes; i++) {
            results.add(pool.submit(() -> {
                go.await();
                var response = mvc.perform(AuthSupport.mobileRefresh(target.refreshToken()))
                        .andReturn()
                        .getResponse();
                return response.getStatus() == 200
                        ? AuthSupport.tokensOf(response, true).refreshToken()
                        : null;
            }));
        }
        go.countDown();
        List<String> issued = new ArrayList<>();
        for (Future<String> result : results) {
            String token = result.get();
            if (token != null) {
                issued.add(token);
            }
        }
        pool.shutdown();

        // then no token that a refresh handed out works, and neither does the original
        for (String token : issued) {
            assertThat(refreshStatus(new Tokens("", token))).isEqualTo(401);
        }
        assertThat(refreshStatus(target)).isEqualTo(401);
    }
}
