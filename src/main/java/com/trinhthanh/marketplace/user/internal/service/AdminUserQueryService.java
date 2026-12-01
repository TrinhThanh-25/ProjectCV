package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import com.trinhthanh.marketplace.user.UserErrorCode;
import com.trinhthanh.marketplace.user.internal.repository.AdminUserListQuery;
import com.trinhthanh.marketplace.user.internal.repository.AdminUserListQuery.DetailRow;
import com.trinhthanh.marketplace.user.internal.repository.AdminUserListQuery.Filter;
import com.trinhthanh.marketplace.user.internal.repository.AdminUserListQuery.Result;
import com.trinhthanh.marketplace.user.internal.repository.AdminUserListQuery.Row;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What an Admin reads about Users. */
@Service
@Transactional(readOnly = true)
public class AdminUserQueryService {

    private final AdminUserListQuery query;
    private final Clock clock;

    public AdminUserQueryService(AdminUserListQuery query, Clock clock) {
        this.query = query;
        this.clock = clock;
    }

    /** One User in full. An unknown ID is USER_NOT_FOUND. */
    public AdminUserDetailView detail(UserId id) {
        DetailRow detail = query.findDetail(id.value(), clock.instant())
                .orElseThrow(() -> new DomainException(UserErrorCode.USER_NOT_FOUND));
        Row row = detail.row();
        return new AdminUserDetailView(
                new AdminUserView(
                        row.id(),
                        row.email(),
                        row.displayName(),
                        row.roles(),
                        row.status(),
                        row.emailVerified(),
                        row.createdAt()),
                detail.suspendedAt(),
                detail.suspensionReason(),
                detail.loginLockedUntil(),
                detail.lastActiveAt());
    }

    public OffsetPage<AdminUserView> list(AdminUserSearch search, OffsetPageRequest page) {
        Filter filter = new Filter(search.text(), search.role(), search.status(), search.emailVerified());
        Result result = query.find(filter, search.sort().orderBy(), page.size(), page.offset());
        List<AdminUserView> views = result.rows().stream()
                .map(row -> new AdminUserView(
                        row.id(),
                        row.email(),
                        row.displayName(),
                        row.roles(),
                        row.status(),
                        row.emailVerified(),
                        row.createdAt()))
                .toList();
        return OffsetPage.of(views, page, result.total());
    }
}
