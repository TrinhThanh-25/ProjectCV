package com.trinhthanh.marketplace.engagement.internal.repository;

import com.trinhthanh.marketplace.engagement.internal.entity.ShopFollow;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Follows. Every read and write is scoped to the caller's User ID, so another User's Follow is never reachable. */
public interface ShopFollowRepository extends JpaRepository<ShopFollow, UUID> {

    /** Whether the User follows the Shop now, whatever the Shop's status. */
    @Query(nativeQuery = true, value = """
            select exists (select 1 from shop_follows where user_id = :userId and shop_id = :shopId and status = 'FOLLOWING')
            """)
    boolean isFollowing(@Param("userId") UUID userId, @Param("shopId") UUID shopId);

    /**
     * Makes the User follow the Shop, in one statement guarded by the status: a new row starts at version 0, an
     * {@code UNFOLLOWED} one becomes {@code FOLLOWING} with {@code version + 1} and a new {@code followed_at}, and a
     * {@code FOLLOWING} one is left alone. Parallel follows therefore change one row once. Returns the new version, or
     * null if nothing changed.
     */
    @Query(nativeQuery = true, value = """
            insert into shop_follows (id, user_id, shop_id, status, followed_at, created_at, updated_at, created_by, updated_by, version)
            values (:id, :userId, :shopId, 'FOLLOWING', :now, :now, :now, :userId, :userId, 0)
            on conflict (user_id, shop_id) do update
                set status = 'FOLLOWING', followed_at = :now, version = shop_follows.version + 1,
                    updated_at = :now, updated_by = :userId
                where shop_follows.status <> 'FOLLOWING'
            returning version
            """)
    @Nullable Long follow(
            @Param("id") UUID id,
            @Param("userId") UUID userId,
            @Param("shopId") UUID shopId,
            @Param("now") Instant now);

    /**
     * Makes the User stop following the Shop, guarded by the status: only a {@code FOLLOWING} row changes, to
     * {@code UNFOLLOWED} with {@code version + 1}. Returns the new version, or null if nothing changed.
     */
    @Query(nativeQuery = true, value = """
            update shop_follows
            set status = 'UNFOLLOWED', version = version + 1, updated_at = :now, updated_by = :userId
            where user_id = :userId and shop_id = :shopId and status = 'FOLLOWING'
            returning version
            """)
    @Nullable Long unfollow(@Param("userId") UUID userId, @Param("shopId") UUID shopId, @Param("now") Instant now);

    /**
     * The User's followed Shops, newest followed first, as a read-only join to {@code shops}, which the {@code shop}
     * module owns. The join keeps its rule: only {@code ACTIVE} Shops are listed, and its columns for the name, Slug
     * and logo are read as they are.
     */
    @Query(nativeQuery = true, value = """
            select f.shop_id as shopId, s.slug as slug, s.name as name, s.logo_image_id as logoImageId,
                   f.followed_at as followedAt
            from shop_follows f
            join shops s on s.id = f.shop_id and s.status = 'ACTIVE'
            where f.user_id = :userId and f.status = 'FOLLOWING'
            order by f.followed_at desc, f.shop_id desc
            """)
    List<FollowedShopRow> firstPage(@Param("userId") UUID userId, Limit limit);

    /** As {@link #firstPage}, for the rows after the cursor {@code (followedAt, shopId)}. */
    @Query(nativeQuery = true, value = """
            select f.shop_id as shopId, s.slug as slug, s.name as name, s.logo_image_id as logoImageId,
                   f.followed_at as followedAt
            from shop_follows f
            join shops s on s.id = f.shop_id and s.status = 'ACTIVE'
            where f.user_id = :userId and f.status = 'FOLLOWING'
              and (f.followed_at < :at or (f.followed_at = :at and f.shop_id < :shopId))
            order by f.followed_at desc, f.shop_id desc
            """)
    List<FollowedShopRow> pageAfter(
            @Param("userId") UUID userId, @Param("at") Instant at, @Param("shopId") UUID shopId, Limit limit);
}
