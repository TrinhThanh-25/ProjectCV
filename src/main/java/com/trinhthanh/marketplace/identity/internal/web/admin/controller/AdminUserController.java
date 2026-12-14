package com.trinhthanh.marketplace.identity.internal.web.admin.controller;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserQueryService;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserSearch;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserSort;
import com.trinhthanh.marketplace.identity.internal.web.admin.request.AdminUserListParams;
import com.trinhthanh.marketplace.identity.internal.web.admin.response.AdminUserDetailResponse;
import com.trinhthanh.marketplace.identity.internal.web.admin.response.AdminUserResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What an Admin reads about Users. Every route under {@code /api/v1/admin} needs {@code ADMIN} (SecurityConfiguration). */
@RestController
@RequestMapping("/api/v1/admin/users")
class AdminUserController {

    private final AdminUserQueryService queries;
    private final ImageUrls imageUrls;

    AdminUserController(AdminUserQueryService queries, ImageUrls imageUrls) {
        this.queries = queries;
        this.imageUrls = imageUrls;
    }

    @GetMapping
    OffsetPage<AdminUserResponse> list(
            @Valid @ParameterObject AdminUserListParams params, @ParameterObject OffsetPageRequest page) {
        AdminUserSort order = AdminUserSort.parse(params.sort()).orElseThrow();
        return queries.list(
                        new AdminUserSearch(params.q(), params.role(), params.status(), params.emailVerified(), order),
                        page)
                .map(AdminUserResponse::from);
    }

    @GetMapping("/{id}")
    AdminUserDetailResponse detail(@PathVariable UUID id) {
        return AdminUserDetailResponse.from(queries.detail(new UserId(id)), imageUrls);
    }
}
