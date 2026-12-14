package com.trinhthanh.marketplace.shop.internal.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The Admin's list of Shops (seller-shop, ticket 05). Every test finds its Shops by a unique marker in the name. */
@IntegrationTest
@AutoConfigureMockMvc
class AdminShopListIT {

    private final MockMvc mvc;
    private final IdentityDb db;

    AdminShopListIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    private Tokens admin() throws Exception {
        return AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
    }

    private static String marker() {
        return "mk" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    /** A new Seller with a Shop of this name, left active or deactivated. */
    private void shop(String name, boolean active) throws Exception {
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        assertThat(SellerSupport.createShop(mvc, seller, name)).isEqualTo(201);
        if (!active) {
            mvc.perform(post("/api/v1/seller/shop/deactivate").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                    .andExpect(status().isOk());
        }
    }

    private ResultActions list(Tokens caller, String query) throws Exception {
        return mvc.perform(get("/api/v1/admin/shops?" + query).header(HttpHeaders.AUTHORIZATION, caller.bearer()));
    }

    private List<String> names(Tokens caller, String query) throws Exception {
        String body = list(caller, query)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.content[*].name");
    }

    @Test
    @DisplayName("Shops come newest first, in pages, with the listed fields")
    void newestFirstWithPages() throws Exception {
        // given
        Tokens admin = admin();
        String m = marker();
        shop(m + " one", true);
        shop(m + " two", true);
        shop(m + " three", true);

        // when / then
        assertThat(names(admin, "name=" + m)).containsExactly(m + " three", m + " two", m + " one");
        list(admin, "name=" + m + "&size=2&page=1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value(m + " one"))
                .andExpect(jsonPath("$.content[0].id").isString())
                .andExpect(jsonPath("$.content[0].slug").isString())
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[0].ownerId").isString())
                .andExpect(jsonPath("$.content[0].createdAt").isString())
                .andExpect(jsonPath("$.content[0].addressLine").doesNotExist())
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));
    }

    @Test
    @DisplayName("name matches part of the name in any case, and status matches exactly")
    void filtersByNameAndStatus() throws Exception {
        // given
        Tokens admin = admin();
        String m = marker();
        shop(m + " Active", true);
        shop(m + " Sleeping", false);

        // when / then
        assertThat(names(admin, "name=" + m.toUpperCase(Locale.ROOT))).hasSize(2);
        assertThat(names(admin, "name=" + m + "&status=INACTIVE")).containsExactly(m + " Sleeping");
        assertThat(names(admin, "name=" + m + "&status=ACTIVE")).containsExactly(m + " Active");
        assertThat(names(admin, "name=" + m + "%")).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
            strings = {"size=101", "size=0", "page=-1", "sort=name,asc", "sort=createdAt", "status=BANNED", "name=   "})
    @DisplayName("A bad size, page, sort or filter is 400 VALIDATION_FAILED")
    void sizeLimitAndSortWhitelist(String query) throws Exception {
        list(admin(), query)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("createdAt,asc is allowed and size 100 is the upper bound")
    void ascendingAndMaxSizeAreAccepted() throws Exception {
        Tokens admin = admin();
        list(admin, "sort=createdAt,asc&size=100").andExpect(status().isOk());
    }

    @Test
    @DisplayName("A Seller and a Buyer get 403")
    void sellerAndBuyerAre403() throws Exception {
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        Tokens buyer = AuthSupport.registerMobile(mvc);
        for (Tokens caller : List.of(seller, buyer)) {
            list(caller, "")
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Test
    @DisplayName("The list runs the same number of queries for 1 or many Shops")
    void listRunsConstantQueries() throws Exception {
        // given
        Tokens admin = admin();
        String m = marker();
        shop(m + " a", true);
        int one = QueryCounter.count(() -> list(admin, "name=" + m).andExpect(status().isOk()));
        shop(m + " b", true);
        shop(m + " c", true);

        // when
        int three = QueryCounter.count(() -> list(admin, "name=" + m).andExpect(status().isOk()));

        // then
        assertThat(three).isEqualTo(one);
    }
}
