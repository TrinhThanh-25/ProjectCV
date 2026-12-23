package com.trinhthanh.marketplace.storefront.internal.web.buyer.controller;

import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.storefront.internal.service.ProductPageQueryService;
import com.trinhthanh.marketplace.storefront.internal.web.buyer.response.ProductPageResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The public Product page: anyone reads it, signed in or not. */
@RestController
@RequestMapping("/api/v1/products")
class ProductPageController {

    private final ProductPageQueryService pages;
    private final ImageUrls imageUrls;

    ProductPageController(ProductPageQueryService pages, ImageUrls imageUrls) {
        this.pages = pages;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "404", description = "STOREFRONT_PRODUCT_NOT_FOUND", content = @Content)
    @GetMapping("/{slug}")
    ProductPageResponse page(@PathVariable String slug) {
        return ProductPageResponse.from(pages.bySlug(slug), imageUrls);
    }
}
