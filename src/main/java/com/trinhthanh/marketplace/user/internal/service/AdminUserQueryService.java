package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import com.trinhthanh.marketplace.user.internal.repository.AdminUserListQuery;
import com.trinhthanh.marketplace.user.internal.repository.AdminUserListQuery.Filter;
import com.trinhthanh.marketplace.user.internal.repository.AdminUserListQuery.Result;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What an Admin reads about Users. */
@Service
@Transactional(readOnly = true)
public class AdminUserQueryService {

    private final AdminUserListQuery query;

    public AdminUserQueryService(AdminUserListQuery query) {
        this.query = query;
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
