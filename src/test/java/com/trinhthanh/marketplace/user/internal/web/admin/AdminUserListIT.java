package com.trinhthanh.marketplace.user.internal.web.admin;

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
    @DisplayName("q matches part of the email or of the display name, in any case, and a row has the listed fields")
    void searchByEmailAndDisplayName() throws Exception {
        Tokens admin = admin();
        String marker = marker();
        String byEmail = user(marker, "alpha", "Plain Name");
        String byName = user("zz", "beta", "Name " + marker.toUpperCase(Locale.ROOT) + " Here");

        List<String> found = emails(admin, "q=" + marker.toUpperCase(Locale.ROOT));
        assertThat(found).contains(byEmail, byName);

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

    @Test
    @DisplayName("role, status and emailVerified filter alone and combine with AND")
    void filters() throws Exception {
        Tokens admin = admin();
        String marker = marker();
        String plain = user(marker, "plain", "P");
        String seller = user(marker, "seller", "S");
        String suspended = user(marker, "susp", "X");
        String verified = user(marker, "ver", "V");
        db.grantRole(seller, "SELLER");
        jdbc.update(
                "update identity.users set status='SUSPENDED', suspended_at=now(), suspension_reason='r' where email=?",
                suspended);
        jdbc.update("update identity.users set email_verified_at=now() where email in (?, ?)", verified, seller);

        assertThat(emails(admin, "q=" + marker + "&role=SELLER")).containsExactly(seller);
        assertThat(emails(admin, "q=" + marker + "&status=SUSPENDED")).containsExactly(suspended);
        assertThat(emails(admin, "q=" + marker + "&status=ACTIVE")).containsExactlyInAnyOrder(plain, seller, verified);
        assertThat(emails(admin, "q=" + marker + "&emailVerified=true")).containsExactlyInAnyOrder(seller, verified);
        assertThat(emails(admin, "q=" + marker + "&emailVerified=false")).containsExactlyInAnyOrder(plain, suspended);
        assertThat(emails(admin, "q=" + marker + "&role=SELLER&status=ACTIVE&emailVerified=true"))
                .containsExactly(seller);
        assertThat(emails(admin, "q=" + marker + "&role=SELLER&status=SUSPENDED"))
                .isEmpty();
    }

    @Test
    @DisplayName("sort is createdAt desc by default; createdAt asc, email asc and desc work; ties break on the ID")
    void sorts() throws Exception {
        Tokens admin = admin();
        String marker = marker();
        String first = user(marker, "b", "N");
        String second = user(marker, "a", "N");
        String third = user(marker, "c", "N");
        Instant base = Instant.parse("2020-01-01T00:00:00Z");
        setCreated(first, base);
        setCreated(second, base.plusSeconds(10));
        setCreated(third, base.plusSeconds(20));
        String q = "q=" + marker;

        assertThat(emails(admin, q)).containsExactly(third, second, first);
        assertThat(emails(admin, q + "&sort=createdAt,desc")).containsExactly(third, second, first);
        assertThat(emails(admin, q + "&sort=createdAt,asc")).containsExactly(first, second, third);
        assertThat(emails(admin, q + "&sort=email,asc")).containsExactly(second, first, third);
        assertThat(emails(admin, q + "&sort=email,desc")).containsExactly(third, first, second);

        // Same createdAt: the ID decides, in the direction of the sort.
        setCreated(first, base);
        setCreated(second, base);
        setCreated(third, base);
        List<@Nullable String> byIdAsc = jdbc.queryForList(
                "select email from identity.users where email like ? order by id asc",
                String.class,
                "%" + marker + "%");
        assertThat(emails(admin, q + "&sort=createdAt,asc")).containsExactlyElementsOf(byIdAsc);
        assertThat(emails(admin, q + "&sort=createdAt,desc")).containsExactlyElementsOf(byIdAsc.reversed());
    }

    private void setCreated(String email, Instant at) {
        jdbc.update("update identity.users set created_at = ? where email = ?", Timestamp.from(at), email);
    }

    @Test
    @DisplayName("Page metadata is right, and the last page is partial")
    void paging() throws Exception {
        Tokens admin = admin();
        String marker = marker();
        for (int i = 0; i < 5; i++) {
            user(marker, "p" + i, "N");
        }
        String q = "q=" + marker + "&sort=email,asc&size=2";
        list(admin, q)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(5))
                .andExpect(jsonPath("$.page.totalPages").value(3));
        list(admin, q + "&page=2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.number").value(2));
        list(admin, q + "&page=3")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(5));
        list(admin, "q=" + marker).andExpect(jsonPath("$.page.size").value(20));
    }

    @Test
    @DisplayName("A bad sort, a size over 100, a too-long q and other bad parameters are 400 VALIDATION_FAILED")
    void validation() throws Exception {
        Tokens admin = admin();
        for (String query : List.of(
                "sort=passwordHash,asc",
                "sort=email",
                "sort=email,sideways",
                "size=101",
                "size=0",
                "page=-1",
                "q=" + "a".repeat(101),
                "q=   ",
                "role=OWNER",
                "status=BANNED",
                "emailVerified=maybe")) {
            list(admin, query)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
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
    @DisplayName("A BUYER and a SELLER get 403 ACCESS_DENIED, and an anonymous caller gets 401")
    void accessControl() throws Exception {
        Tokens buyer = AuthSupport.registerMobile(mvc);
        String sellerEmail = AuthSupport.newEmail();
        AuthSupport.register(mvc, sellerEmail, true);
        db.grantRole(sellerEmail, "SELLER");
        Tokens seller = AuthSupport.loginMobile(mvc, sellerEmail, AuthSupport.PASSWORD);
        for (Tokens caller : List.of(buyer, seller)) {
            list(caller, "")
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
        mvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }
}
