package com.trinhthanh.marketplace.shop.internal.web.admin;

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
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The Admin's detail of one Shop (seller-shop, ticket 05). */
@IntegrationTest
@AutoConfigureMockMvc
class AdminShopDetailIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    AdminShopDetailIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private ResultActions detail(Tokens caller, String id) throws Exception {
        return mvc.perform(get("/api/v1/admin/shops/" + id).header(HttpHeaders.AUTHORIZATION, caller.bearer()));
    }

    /** Creates a Shop for a new Seller and returns {shopId, ownerId}. */
    private String[] shop(String name) throws Exception {
        String email = AuthSupport.newEmail();
        Tokens seller = SellerSupport.registerSeller(mvc, db, email);
        String body = mvc.perform(SellerSupport.createShopRequest(seller, name))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String owner = String.valueOf(jdbc.queryForObject("select id from users where email = ?", UUID.class, email));
        return new String[] {JsonPath.read(body, "$.id"), owner};
    }

    @Test
    @DisplayName("The detail has the profile, the status and the owner's User ID, and no email")
    void showsProfileStatusAndOwner() throws Exception {
        // given
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        String[] shop = shop("Detail " + UUID.randomUUID());

        // when / then
        detail(admin, shop[0])
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(shop[0]))
                .andExpect(jsonPath("$.ownerId").value(shop[1]))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.slug").isString())
                .andExpect(jsonPath("$.addressLine").value(SellerSupport.ADDRESS))
                .andExpect(jsonPath("$.createdAt").isString())
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.ownerEmail").doesNotExist());
    }

    @Test
    @DisplayName("An unknown ID is 404 SHOP_NOT_FOUND")
    void unknownIdIs404() throws Exception {
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        detail(admin, UUID.randomUUID().toString())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
    }

    @Test
    @DisplayName("A Seller and a Buyer get 403")
    void sellerAndBuyerAre403() throws Exception {
        String id = shop("Guarded " + UUID.randomUUID())[0];
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        Tokens buyer = AuthSupport.registerMobile(mvc);
        for (Tokens caller : List.of(seller, buyer)) {
            detail(caller, id)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Test
    @DisplayName("The detail runs a constant number of queries")
    void detailRunsConstantQueries() throws Exception {
        // given
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        String id = shop("Counted " + UUID.randomUUID())[0];

        // when
        int queries = QueryCounter.count(() -> detail(admin, id).andExpect(status().isOk()));

        // then
        assertThat(queries).isLessThanOrEqualTo(2);
    }
}
