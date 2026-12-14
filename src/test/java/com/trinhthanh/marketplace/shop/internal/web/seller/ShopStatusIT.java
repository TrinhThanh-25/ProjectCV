package com.trinhthanh.marketplace.shop.internal.web.seller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Shop deactivation and reactivation (seller-shop, ticket 04, stories 22-25). */
@IntegrationTest
@AutoConfigureMockMvc
class ShopStatusIT {

    private final MockMvc mvc;
    private final IdentityDb db;

    ShopStatusIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
    }

    private Tokens sellerWithShop(String name) throws Exception {
        Tokens seller = seller();
        assertThat(SellerSupport.createShop(mvc, seller, name)).isEqualTo(201);
        return seller;
    }

    private static MockHttpServletRequestBuilder replace(Tokens caller, String body) {
        return put("/api/v1/seller/shop")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static MockHttpServletRequestBuilder action(Tokens caller, String action) {
        return post("/api/v1/seller/shop/" + action).header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    @Test
    @DisplayName("A Seller deactivates and reactivates their Shop")
    void deactivatesAndReactivates() throws Exception {
        Tokens seller = sellerWithShop("Pausable");

        mvc.perform(action(seller, "deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));
        mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.status").value("INACTIVE"));
        mvc.perform(action(seller, "reactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Repeating an action is 200 and changes nothing")
    void sameStatusIsHarmless() throws Exception {
        Tokens seller = sellerWithShop("Idempotent");

        mvc.perform(action(seller, "reactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mvc.perform(action(seller, "deactivate")).andExpect(status().isOk());
        mvc.perform(action(seller, "deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    @DisplayName("A deactivated Shop can still be edited and keeps its status")
    void inactiveShopCanBeEdited() throws Exception {
        Tokens seller = sellerWithShop("Dormant");
        mvc.perform(action(seller, "deactivate")).andExpect(status().isOk());

        mvc.perform(replace(seller, """
                        {"name":"Dormant Two","addressLine":"%s"}""".formatted(SellerSupport.ADDRESS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dormant Two"))
                .andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    @DisplayName("Without a Shop both actions are 404 SHOP_NOT_FOUND")
    void noShopIs404() throws Exception {
        Tokens seller = seller();

        for (String action : new String[] {"deactivate", "reactivate"}) {
            mvc.perform(action(seller, action))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
        }
    }
}
