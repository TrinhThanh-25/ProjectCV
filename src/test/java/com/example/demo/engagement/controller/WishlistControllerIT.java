package com.example.demo.engagement.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.user.enums.PermissionName;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class WishlistControllerIT extends ApiIntegrationSupport {

    @Test
    void getWishlist_shouldReturnOnlyOwnedProductCards() throws Exception {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        Long other = users.user();
        Long user = identities.user(PermissionName.WISHLIST_MANAGE);
        engagement.wishlist(user, first.productId(), LocalDateTime.now().minusDays(1));
        engagement.wishlist(other, second.productId(), LocalDateTime.now().minusDays(1));

        mvc.perform(get("/api/me/wishlist").cookie(accessToken(user)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(first.productId()));
    }

    @Test
    void addProduct_shouldCommitWishlistAndReturnProductCard() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = identities.user(PermissionName.WISHLIST_MANAGE);

        mvc.perform(
            withCsrf(post("/api/me/wishlist/products/{id}", catalog.productId())).cookie(
                accessToken(user)
            )
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(catalog.productId()));

        assertThat(
            jdbc.queryForObject(
                "SELECT user_id FROM wishlist WHERE product_id=?",
                Long.class,
                catalog.productId()
            )
        ).isEqualTo(user);
    }

    @Test
    void addProduct_shouldReturnConflictWithoutDuplicateRow_whenAlreadyAdded() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = identities.user(PermissionName.WISHLIST_MANAGE);
        engagement.wishlist(user, catalog.productId(), LocalDateTime.now().minusDays(1));

        mvc.perform(
            withCsrf(post("/api/me/wishlist/products/{id}", catalog.productId())).cookie(
                accessToken(user)
            )
        ).andExpect(status().isConflict());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM wishlist", Integer.class)).isEqualTo(
            1
        );
    }

    @Test
    void removeProduct_shouldDeleteOnlyOwnedWishlistEntry() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        Long other = users.user();
        Long user = identities.user(PermissionName.WISHLIST_MANAGE);
        engagement.wishlist(user, catalog.productId(), LocalDateTime.now().minusDays(1));
        engagement.wishlist(other, catalog.productId(), LocalDateTime.now().minusDays(1));

        mvc.perform(
            withCsrf(delete("/api/me/wishlist/products/{id}", catalog.productId())).cookie(
                accessToken(user)
            )
        ).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT user_id FROM wishlist", Long.class)).isEqualTo(
            other
        );
    }

    @Test
    void removeProduct_shouldReturnNotFound_whenOnlyAnotherUserHasEntry() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        Long other = users.user();
        Long user = identities.user(PermissionName.WISHLIST_MANAGE);
        engagement.wishlist(other, catalog.productId(), LocalDateTime.now().minusDays(1));

        mvc.perform(
            withCsrf(delete("/api/me/wishlist/products/{id}", catalog.productId())).cookie(
                accessToken(user)
            )
        ).andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM wishlist", Integer.class)).isEqualTo(
            1
        );
    }
}
