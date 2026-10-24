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

class FollowedShopControllerIT extends ApiIntegrationSupport {

    @Test
    void getFollowedShops_shouldSortByPublicShopId_whenMembershipsWereAddedInReverseOrder() throws Exception {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        Long user = identities.user(PermissionName.SHOP_FOLLOW_MANAGE);
        engagement.follow(user, second.shopId(), Instant.now());
        engagement.follow(user, first.shopId(), Instant.now());

        mvc.perform(get("/api/me/followed-shops").cookie(accessToken(user))
                .param("size", "1").param("sort", "id,asc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(first.shopId()))
            .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void getFollowedShops_shouldExcludeOtherUsersFollows() throws Exception {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        Long other = users.user();
        Long user = identities.user(PermissionName.SHOP_FOLLOW_MANAGE);
        engagement.follow(user, first.shopId(), Instant.now().minus(1, ChronoUnit.DAYS));
        engagement.follow(other, second.shopId(), Instant.now().minus(1, ChronoUnit.DAYS));

        mvc.perform(get("/api/me/followed-shops").cookie(accessToken(user)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].id").value(first.shopId()));
    }

    @Test
    void followShop_shouldCommitFollowForAuthenticatedUser() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = identities.user(PermissionName.SHOP_FOLLOW_MANAGE);

        mvc.perform(
            withCsrf(post("/api/me/followed-shops/{shop}", catalog.shopId())).cookie(
                accessToken(user)
            )
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shopId").value(catalog.shopId()))
            .andExpect(jsonPath("$.followedAt").isNotEmpty());

        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_shop_follows WHERE user_id=? AND shop_id=?",
                Integer.class,
                user,
                catalog.shopId()
            )
        ).isEqualTo(1);
    }

    @Test
    void followShop_shouldReturnConflictWithoutDuplicateRow_whenAlreadyFollowed() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = identities.user(PermissionName.SHOP_FOLLOW_MANAGE);
        engagement.follow(user, catalog.shopId(), Instant.now().minus(1, ChronoUnit.DAYS));

        mvc.perform(
            withCsrf(post("/api/me/followed-shops/{shop}", catalog.shopId())).cookie(
                accessToken(user)
            )
        ).andExpect(status().isConflict());

        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM user_shop_follows", Integer.class)
        ).isEqualTo(1);
    }

    @Test
    void unfollowShop_shouldRemoveOnlyAuthenticatedUsersFollow() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        Long other = users.user();
        Long user = identities.user(PermissionName.SHOP_FOLLOW_MANAGE);
        engagement.follow(user, catalog.shopId(), Instant.now().minus(1, ChronoUnit.DAYS));
        engagement.follow(other, catalog.shopId(), Instant.now().minus(1, ChronoUnit.DAYS));

        mvc.perform(
            withCsrf(delete("/api/me/followed-shops/{shop}", catalog.shopId())).cookie(
                accessToken(user)
            )
        ).andExpect(status().isNoContent());

        assertThat(
            jdbc.queryForObject("SELECT user_id FROM user_shop_follows", Long.class)
        ).isEqualTo(other);
    }

    @Test
    void getFollowedShops_shouldReturnForbidden_whenPermissionIsMissing() throws Exception {
        Long user = identities.user();

        mvc.perform(get("/api/me/followed-shops").cookie(accessToken(user))).andExpect(
            status().isForbidden()
        );
    }
}
