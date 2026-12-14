package com.trinhthanh.marketplace.shop.internal.web.admin.controller;

import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import com.trinhthanh.marketplace.shop.internal.service.ShopQueryService;
import com.trinhthanh.marketplace.shop.internal.web.admin.request.AdminShopListParams;
import com.trinhthanh.marketplace.shop.internal.web.admin.response.AdminShopDetailResponse;
import com.trinhthanh.marketplace.shop.internal.web.admin.response.AdminShopResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What an Admin reads about Shops. Every route under {@code /api/v1/admin} needs {@code ADMIN} (SecurityConfiguration). */
@RestController
@RequestMapping("/api/v1/admin/shops")
class AdminShopController {

    private final ShopQueryService queries;
    private final ImageUrls imageUrls;

    AdminShopController(ShopQueryService queries, ImageUrls imageUrls) {
        this.queries = queries;
        this.imageUrls = imageUrls;
    }

    @GetMapping
    OffsetPage<AdminShopResponse> list(
            @Valid @ParameterObject AdminShopListParams params, @ParameterObject OffsetPageRequest page) {
        return queries.list(params.name(), params.status(), params.sort().endsWith("asc"), page)
                .map(AdminShopResponse::from);
    }

    @GetMapping("/{id}")
    AdminShopDetailResponse detail(@PathVariable UUID id) {
        return AdminShopDetailResponse.from(queries.byId(id), imageUrls);
    }
}
