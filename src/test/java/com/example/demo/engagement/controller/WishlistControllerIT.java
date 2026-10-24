package com.example.demo.engagement.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.user.enums.PermissionName;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;

class WishlistControllerIT extends ApiIntegrationSupport {

    @Test
    void getWishlist_shouldSortByPublicProductId_whenMembershipsWereAddedInReverseOrder() throws Exception {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        Long user = identities.user(PermissionName.WISHLIST_MANAGE);
        engagement.wishlist(user, second.productId(), Instant.now());
        engagement.wishlist(user, first.productId(), Instant.now());

        mvc.perform(get("/api/me/wishlist").cookie(accessToken(user))
                .param("size", "1").param("sort", "id,asc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(first.productId()))
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.last").value(false));
    }

    @Test
    void getWishlist_shouldReturnOnlyOwnedProductCards() throws Exception {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        Long other = users.user();
        Long user = identities.user(PermissionName.WISHLIST_MANAGE);
        engagement.wishlist(user, first.productId(), Instant.now().minus(1, ChronoUnit.DAYS));
        engagement.wishlist(other, second.productId(), Instant.now().minus(1, ChronoUnit.DAYS));

        mvc.perform(get("/api/me/wishlist").cookie(accessToken(user)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].id").value(first.productId()));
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
        engagement.wishlist(user, catalog.productId(), Instant.now().minus(1, ChronoUnit.DAYS));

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
        engagement.wishlist(user, catalog.productId(), Instant.now().minus(1, ChronoUnit.DAYS));
        engagement.wishlist(other, catalog.productId(), Instant.now().minus(1, ChronoUnit.DAYS));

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
        engagement.wishlist(other, catalog.productId(), Instant.now().minus(1, ChronoUnit.DAYS));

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
