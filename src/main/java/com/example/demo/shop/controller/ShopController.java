package com.example.demo.shop.controller;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.pagination.PaginationSupport;
import com.example.demo.common.response.PageResponse;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.service.ShopService;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/shops")
public class ShopController {

    private static final Map<String, String> SORT_FIELDS =
            Map.of(
                    "id",
                    "id",
                    "productName",
                    "productName",
                    "price",
                    "price",
                    "rating",
                    "rating",
                    "soldCount",
                    "soldCount",
                    "reviewCount",
                    "reviewCount",
                    "firstPublishedAt",
                    "firstPublishedAt");

    private final ShopService shopService;
    private final ProductService productService;

    public ShopController(ShopService shopService, ProductService productService) {
        this.shopService = shopService;
        this.productService = productService;
    }

    @GetMapping("/{shopId}")
    public ResponseEntity<ShopResponse> getShop(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long shopId
    ) {
        Long userId = jwt == null ? null : JwtUtils.getUserId(jwt);
        ShopResponse shopResponse = shopService.getShop(userId, shopId);
        return ResponseEntity.ok(shopResponse);
    }

    @GetMapping("/{shopId}/products")
    public ResponseEntity<PageResponse<ProductCardResponse>> getShopProducts(
            @PathVariable Long shopId,
            @jakarta.validation.Valid @org.springframework.web.bind.annotation.ModelAttribute
                    com.example.demo.catalog.dto.request.ProductFilter filter,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC)
                    Pageable pageable,
            @RequestParam MultiValueMap<String, String> parameters) {
        com.example.demo.common.validation.FilterParameters.validate(
                parameters,
                com.example.demo.common.validation.FilterParameters.allowed(
                        "minPrice", "maxPrice", "minRating", "inStock"),
                java.util.Set.of("sort"));
        filter.validate();
        PageResponse<ProductCardResponse> productResponses = productService.getProductsForShop(
            shopId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters), filter
        );
        return ResponseEntity.ok(productResponses);
    }
}
