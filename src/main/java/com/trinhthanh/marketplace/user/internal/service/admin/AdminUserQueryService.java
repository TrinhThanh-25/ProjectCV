package com.trinhthanh.marketplace.user.internal.service.admin;

import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import com.trinhthanh.marketplace.user.internal.repository.AdminUserListRepository.Filter;
import com.trinhthanh.marketplace.user.internal.repository.AdminUserListRepository.Result;
import com.trinhthanh.marketplace.user.internal.repository.AdminUserListRepository.Row;
import com.trinhthanh.marketplace.user.internal.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What an Admin reads about Users. */
@Service
@Transactional(readOnly = true)
public class AdminUserQueryService {

    private final UserRepository users;

    public AdminUserQueryService(UserRepository users) {
        this.users = users;
    }

    public OffsetPage<AdminUserView> list(AdminUserSearch search, OffsetPageRequest page) {
        Filter filter = new Filter(search.text(), search.role(), search.status(), search.emailVerified());
        Result result = users.findAdminUserPage(filter, search.sort().orderBy(), page.size(), page.offset());
        List<AdminUserView> views =
                result.rows().stream().map(AdminUserQueryService::viewOf).toList();
        return OffsetPage.of(views, page, result.total());
    }

    private static AdminUserView viewOf(Row row) {
        return new AdminUserView(
                row.id(),
                row.email(),
                row.displayName(),
                row.roles(),
                row.status(),
                row.emailVerified(),
                row.createdAt());
    }
}
