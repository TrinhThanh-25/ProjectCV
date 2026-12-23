package com.trinhthanh.marketplace.storefront.internal.web.buyer.controller;

import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.storefront.internal.service.ShopPageQueryService;
import com.trinhthanh.marketplace.storefront.internal.web.buyer.response.ShopPageResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The public Shop page: anyone reads it, signed in or not. */
@RestController
@RequestMapping("/api/v1/shops")
class ShopPageController {

    private final ShopPageQueryService pages;
    private final ImageUrls imageUrls;

    ShopPageController(ShopPageQueryService pages, ImageUrls imageUrls) {
        this.pages = pages;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "404", description = "STOREFRONT_SHOP_NOT_FOUND", content = @Content)
    @GetMapping("/{slug}")
    ShopPageResponse page(@PathVariable String slug) {
        return ShopPageResponse.from(pages.bySlug(slug), imageUrls);
    }
}
