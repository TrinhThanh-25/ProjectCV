package com.trinhthanh.marketplace.identity.internal.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** List and search Users (admin user management, issue 03). Every test finds its Users by a unique marker. */
@IntegrationTest
@AutoConfigureMockMvc
class AdminUserListIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    AdminUserListIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private Tokens admin() throws Exception {
        return AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
    }

    /** Registers a User whose email contains {@code marker} and returns the email. */
    private String user(String marker, String emailTag, String displayName) throws Exception {
        String email = emailTag + "-" + marker + "-" + UUID.randomUUID() + "@example.com";
        mvc.perform(post(email, displayName)).andExpect(status().isCreated());
        return email;
    }

    private static MockHttpServletRequestBuilder post(String email, String displayName) {
        return MockMvcRequestBuilders.post("/api/v1/auth/register")
                .header("X-Client-Type", "mobile")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s","displayName":"%s"}""".formatted(email, AuthSupport.PASSWORD, displayName));
    }

    private ResultActions list(Tokens caller, String query) throws Exception {
        return mvc.perform(get("/api/v1/admin/users?" + query).header(HttpHeaders.AUTHORIZATION, caller.bearer()));
    }

    private List<String> emails(Tokens caller, String query) throws Exception {
        String body = list(caller, query)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.content[*].email");
    }

    private static String marker() {
        return "mk" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    @Test
    @DisplayName("q matches part of the email or of the display name, in any case")
    void searchByEmailAndDisplayName() throws Exception {
        // given
        Tokens admin = admin();
        String marker = marker();
        String byEmail = user(marker, "alpha", "Plain Name");
        String byName = user("zz", "beta", "Name " + marker.toUpperCase(Locale.ROOT) + " Here");

        // when
        List<String> found = emails(admin, "q=" + marker.toUpperCase(Locale.ROOT));

        // then
        assertThat(found).contains(byEmail, byName);
    }

    @Test
    @DisplayName("an underscore in q is a plain character, not a one-character wildcard")
    void underscoreInQueryIsLiteral() throws Exception {
        // given
        Tokens admin = admin();
        String marker = marker();
        String literal = user("zz", "alpha", marker + "a_b");
        user("zz", "beta", marker + "axb");

        // when
        List<String> found = emails(admin, "q=" + marker + "a_b");

        // then
        assertThat(found).containsExactly(literal);
    }

    @Test
    @DisplayName("a percent sign in q is a plain character, not an any-length wildcard")
    void percentInQueryIsLiteral() throws Exception {
        // given
        Tokens admin = admin();
        String marker = marker();
        String literal = user("zz", "alpha", marker + "a%b");
        user("zz", "beta", marker + "axxb");

        // when
        List<String> found = emails(admin, "q=" + marker + "a%b");

        // then
        assertThat(found).containsExactly(literal);
    }

    @Test
    @DisplayName("A row has the listed fields and no password hash")
    void rowHasTheListedFields() throws Exception {
        // given
        Tokens admin = admin();
        String marker = marker();
        user(marker, "alpha", "Plain Name");

        // when / then
        list(admin, "q=" + marker + "&sort=email,asc")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").isString())
                .andExpect(jsonPath("$.content[0].roles[0]").value("BUYER"))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[0].emailVerified").value(false))
                .andExpect(jsonPath("$.content[0].createdAt").isString())
                .andExpect(jsonPath("$.content[0].displayName").isString())
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());
    }

    /** A plain User, a SELLER who is verified, a suspended User and a verified one, all under one marker. */
    private record FilterUsers(String marker, String plain, String seller, String suspended, String verified) {}

    private FilterUsers filterUsers() throws Exception {
        String marker = marker();
        String plain = user(marker, "plain", "P");
        String seller = user(marker, "seller", "S");
        String suspended = user(marker, "susp", "X");
        String verified = user(marker, "ver", "V");
        db.grantRole(seller, "SELLER");
        jdbc.update(
                "update users set status='SUSPENDED', suspended_at=now(), suspension_reason='r' where email=?",
                suspended);
        jdbc.update("update users set email_verified_at=now() where email in (?, ?)", verified, seller);
        return new FilterUsers(marker, plain, seller, suspended, verified);
    }

    @Test
    @DisplayName("role filters to the Users who have it")
    void filtersByRole() throws Exception {
        // given
        Tokens admin = admin();
        FilterUsers users = filterUsers();

        // when
        List<String> found = emails(admin, "q=" + users.marker() + "&role=SELLER");

        // then
        assertThat(found).containsExactly(users.seller());
    }

    @Test
    @DisplayName("The suspend and reinstate routes are gone")
    void suspensionEndpointsAreGone() throws Exception {
        Tokens admin = admin();
        for (String action : List.of("suspend", "reinstate")) {
            mvc.perform(MockMvcRequestBuilders.post("/api/v1/admin/users/" + UUID.randomUUID() + "/" + action)
                            .header(HttpHeaders.AUTHORIZATION, admin.bearer())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\":\"x\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        }
    }

    @Test
    @DisplayName("status filters to the Users in it")
    void filtersByStatus() throws Exception {
        // given
        Tokens admin = admin();
        FilterUsers users = filterUsers();

        // when
        List<String> suspended = emails(admin, "q=" + users.marker() + "&status=SUSPENDED");
        List<String> active = emails(admin, "q=" + users.marker() + "&status=ACTIVE");

        // then
        assertThat(suspended).containsExactly(users.suspended());
        assertThat(active).containsExactlyInAnyOrder(users.plain(), users.seller(), users.verified());
    }

    @Test
    @DisplayName("emailVerified filters to the Users whose email is, or is not, verified")
    void filtersByEmailVerified() throws Exception {
        // given
        Tokens admin = admin();
        FilterUsers users = filterUsers();

        // when
        List<String> verified = emails(admin, "q=" + users.marker() + "&emailVerified=true");
        List<String> unverified = emails(admin, "q=" + users.marker() + "&emailVerified=false");

        // then
        assertThat(verified).containsExactlyInAnyOrder(users.seller(), users.verified());
        assertThat(unverified).containsExactlyInAnyOrder(users.plain(), users.suspended());
    }

    @Test
    @DisplayName("Filters combine with AND")
    void filtersCombineWithAnd() throws Exception {
        // given
        Tokens admin = admin();
        FilterUsers users = filterUsers();

        // when
        List<String> match = emails(admin, "q=" + users.marker() + "&role=SELLER&status=ACTIVE&emailVerified=true");
        List<String> none = emails(admin, "q=" + users.marker() + "&role=SELLER&status=SUSPENDED");

        // then
        assertThat(match).containsExactly(users.seller());
        assertThat(none).isEmpty();
    }

    /** Three Users under one marker, created ten seconds apart: {@code first} (email b), {@code second} (a), {@code third} (c). */
    private record SortUsers(String marker, String first, String second, String third) {

        String q() {
            return "q=" + marker;
        }
    }

    private SortUsers sortUsers() throws Exception {
        String marker = marker();
        String first = user(marker, "b", "N");
        String second = user(marker, "a", "N");
        String third = user(marker, "c", "N");
        Instant base = Instant.parse("2020-01-01T00:00:00Z");
        setCreated(first, base);
        setCreated(second, base.plusSeconds(10));
        setCreated(third, base.plusSeconds(20));
        return new SortUsers(marker, first, second, third);
    }

    @Test
    @DisplayName("The default sort is createdAt desc")
    void sortsByCreatedAtDescByDefault() throws Exception {
        // given
        Tokens admin = admin();
        SortUsers users = sortUsers();

        // when
        List<String> found = emails(admin, users.q());

        // then
        assertThat(found).containsExactly(users.third(), users.second(), users.first());
    }

    @Test
    @DisplayName("createdAt sorts in both directions")
    void sortsByCreatedAt() throws Exception {
        // given
        Tokens admin = admin();
        SortUsers users = sortUsers();

        // when
        List<String> desc = emails(admin, users.q() + "&sort=createdAt,desc");
        List<String> asc = emails(admin, users.q() + "&sort=createdAt,asc");

        // then
        assertThat(desc).containsExactly(users.third(), users.second(), users.first());
        assertThat(asc).containsExactly(users.first(), users.second(), users.third());
    }

    @Test
    @DisplayName("email sorts in both directions")
    void sortsByEmail() throws Exception {
        // given
        Tokens admin = admin();
        SortUsers users = sortUsers();

        // when
        List<String> asc = emails(admin, users.q() + "&sort=email,asc");
        List<String> desc = emails(admin, users.q() + "&sort=email,desc");

        // then
        assertThat(asc).containsExactly(users.second(), users.first(), users.third());
        assertThat(desc).containsExactly(users.third(), users.first(), users.second());
    }

    @Test
    @DisplayName("Users created at the same moment are ordered by their ID, in the direction of the sort")
    void tiesBreakOnTheId() throws Exception {
        // given three Users with one createdAt
        Tokens admin = admin();
        SortUsers users = sortUsers();
        Instant base = Instant.parse("2020-01-01T00:00:00Z");
        setCreated(users.first(), base);
        setCreated(users.second(), base);
        setCreated(users.third(), base);
        List<@Nullable String> byIdAsc = jdbc.queryForList(
                "select email from users where email like ? order by id asc", String.class, "%" + users.marker() + "%");

        // when
        List<String> asc = emails(admin, users.q() + "&sort=createdAt,asc");
        List<String> desc = emails(admin, users.q() + "&sort=createdAt,desc");

        // then
        assertThat(asc).containsExactlyElementsOf(byIdAsc);
        assertThat(desc).containsExactlyElementsOf(byIdAsc.reversed());
    }

    private void setCreated(String email, Instant at) {
        jdbc.update("update users set created_at = ? where email = ?", Timestamp.from(at), email);
    }

    /** Five Users under one marker; returns the query that lists them two to a page, by email. */
    private String fiveUsersQuery() throws Exception {
        String marker = marker();
        for (int i = 0; i < 5; i++) {
            user(marker, "p" + i, "N");
        }
        return "q=" + marker + "&sort=email,asc&size=2";
    }

    @Test
    @DisplayName("The first page has the page size, its number and the totals")
    void firstPageMetadata() throws Exception {
        // given
        Tokens admin = admin();
        String q = fiveUsersQuery();

        // when / then
        list(admin, q)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(5))
                .andExpect(jsonPath("$.page.totalPages").value(3));
    }

    @Test
    @DisplayName("The last page is partial")
    void lastPageIsPartial() throws Exception {
        // given
        Tokens admin = admin();
        String q = fiveUsersQuery();

        // when / then
        list(admin, q + "&page=2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.number").value(2));
    }

    @Test
    @DisplayName("A page past the last is empty and still reports the total")
    void pagePastTheEndIsEmpty() throws Exception {
        // given
        Tokens admin = admin();
        String q = fiveUsersQuery();

        // when / then
        list(admin, q + "&page=3")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(5));
    }

    @Test
    @DisplayName("The page size is 20 when none is given")
    void defaultPageSize() throws Exception {
        // given
        Tokens admin = admin();
        String marker = marker();
        user(marker, "p", "N");

        // when / then
        list(admin, "q=" + marker).andExpect(jsonPath("$.page.size").value(20));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
            strings = {
                "sort=passwordHash,asc",
                "sort=email",
                "sort=email,sideways",
                "size=101",
                "size=0",
                "page=-1",
                "q=   ",
                "role=OWNER",
                "status=BANNED",
                "emailVerified=maybe"
            })
    @DisplayName("A bad sort, size, page, q or filter value is 400 VALIDATION_FAILED")
    void badParametersAreRefused(String query) throws Exception {
        // given
        Tokens admin = admin();

        // when / then
        list(admin, query)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("A q over 100 characters is 400 VALIDATION_FAILED")
    void tooLongQIsRefused() throws Exception {
        // given
        Tokens admin = admin();

        // when / then
        list(admin, "q=" + "a".repeat(101))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("A q of 100 characters and a size of 100 are the accepted upper bounds")
    void upperBoundsAreAccepted() throws Exception {
        // given
        Tokens admin = admin();

        // when / then
        list(admin, "q=" + "a".repeat(100)).andExpect(status().isOk());
        list(admin, "size=100").andExpect(status().isOk());
    }

    @Test
    @DisplayName("A page runs the same two statements for 1 row as for 20 rows with several roles each (N+1 guard)")
    void queryCountDoesNotGrowWithRows() throws Exception {
        // given 20 Users, each with three roles
        Tokens admin = admin();
        String marker = marker();
        for (int i = 0; i < 20; i++) {
            String email = user(marker, "n" + i, "N");
            db.grantRole(email, "SELLER");
            db.grantRole(email, "ADMIN");
        }

        // when a page of 1 and a page of 20 are read
        int forOne = QueryCounter.count(
                () -> assertThat(emails(admin, "q=" + marker + "&size=1")).hasSize(1));
        int forTwenty = QueryCounter.count(
                () -> assertThat(emails(admin, "q=" + marker + "&size=20")).hasSize(20));

        // then the count and the page are two statements, however many rows and roles there are
        assertThat(forTwenty).isEqualTo(forOne).isEqualTo(2);
    }

    @Test
    @DisplayName("A BUYER and a SELLER get 403 ACCESS_DENIED")
    void buyerAndSellerAreForbidden() throws Exception {
        // given
        Tokens buyer = AuthSupport.registerMobile(mvc);
        String sellerEmail = AuthSupport.newEmail();
        AuthSupport.register(mvc, sellerEmail, true);
        db.grantRole(sellerEmail, "SELLER");
        Tokens seller = AuthSupport.loginMobile(mvc, sellerEmail, AuthSupport.PASSWORD);

        // when / then
        for (Tokens caller : List.of(buyer, seller)) {
            list(caller, "")
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Test
    @DisplayName("An anonymous caller gets 401")
    void anonymousIsUnauthorized() throws Exception {
        // when / then
        mvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    @DisplayName("A list row has no avatar field")
    void listHasNoAvatarField() throws Exception {
        // given
        Tokens admin = admin();
        String marker = marker();
        user(marker, "alpha", "Plain Name");

        // when / then
        list(admin, "q=" + marker)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").isString())
                .andExpect(jsonPath("$.content[0].avatar").doesNotExist());
    }
}
