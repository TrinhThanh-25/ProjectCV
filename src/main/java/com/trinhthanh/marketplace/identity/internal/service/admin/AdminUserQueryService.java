package com.trinhthanh.marketplace.identity.internal.service.admin;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.repository.AdminUserListRepository.DetailRow;
import com.trinhthanh.marketplace.identity.internal.repository.AdminUserListRepository.Filter;
import com.trinhthanh.marketplace.identity.internal.repository.AdminUserListRepository.Result;
import com.trinhthanh.marketplace.identity.internal.repository.AdminUserListRepository.Row;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What an Admin reads about Users. */
@Service
@Transactional(readOnly = true)
public class AdminUserQueryService {

    private final UserRepository users;
    private final Clock clock;

    public AdminUserQueryService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    /** One User in full. An unknown ID is IDENTITY_USER_NOT_FOUND. */
    public AdminUserDetailView detail(UserId id) {
        DetailRow detail = users.findAdminUserDetail(id.value(), clock.instant())
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND));
        Row row = detail.row();
        return new AdminUserDetailView(
                viewOf(row),
                detail.suspendedAt(),
                detail.suspensionReason(),
                detail.loginLockedUntil(),
                detail.lastActiveAt(),
                detail.avatarImageId());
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
