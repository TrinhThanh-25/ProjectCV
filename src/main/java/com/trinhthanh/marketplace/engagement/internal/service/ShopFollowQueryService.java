package com.trinhthanh.marketplace.engagement.internal.service;

import com.trinhthanh.marketplace.engagement.internal.repository.FollowedShopRow;
import com.trinhthanh.marketplace.engagement.internal.repository.ShopFollowRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads a User's Follows: one query for a page, whatever it holds. */
@Service
public class ShopFollowQueryService {

    private final ShopFollowRepository follows;

    ShopFollowQueryService(ShopFollowRepository follows) {
        this.follows = follows;
    }

    /** Whether the User follows this Shop, whatever its status. */
    @Transactional(readOnly = true)
    public boolean isFollowing(UserId user, UUID shopId) {
        return follows.isFollowing(user.value(), shopId);
    }

    /** A page of the User's followed active Shops, newest followed first. The cursor has already been checked. */
    @Transactional(readOnly = true)
    public KeysetPage<FollowedShopView> list(UserId user, KeysetPageRequest page) {
        // One row more than the page tells whether another page follows.
        Limit limit = Limit.of(page.size() + 1);
        List<FollowedShopRow> rows;
        if (page.cursor() == null) {
            rows = follows.firstPage(user.value(), limit);
        } else {
            TimeIdCursor after = TimeIdCursor.decode(page.cursor());
            rows = follows.pageAfter(user.value(), after.at(), after.id(), limit);
        }
        boolean more = rows.size() > page.size();
        List<FollowedShopRow> shown = more ? rows.subList(0, page.size()) : rows;
        @Nullable String next = more
                ? new TimeIdCursor(
                                shown.getLast().getFollowedAt(), shown.getLast().getShopId())
                        .encode()
                : null;
        return new KeysetPage<>(
                shown.stream()
                        .map(r -> new FollowedShopView(
                                r.getShopId(), r.getSlug(), r.getName(), r.getLogoImageId(), r.getFollowedAt()))
                        .toList(),
                next);
    }
}
