package com.trinhthanh.marketplace.catalog.internal.web.seller.controller;

import com.trinhthanh.marketplace.catalog.internal.service.ProductOptionService;
import com.trinhthanh.marketplace.catalog.internal.service.ProductQueryService;
import com.trinhthanh.marketplace.catalog.internal.service.ProductService;
import com.trinhthanh.marketplace.catalog.internal.service.VariantService;
import com.trinhthanh.marketplace.catalog.internal.web.seller.request.OptionEditRequest;
import com.trinhthanh.marketplace.catalog.internal.web.seller.request.OptionRequest;
import com.trinhthanh.marketplace.catalog.internal.web.seller.request.ProductListParams;
import com.trinhthanh.marketplace.catalog.internal.web.seller.request.ProductRequest;
import com.trinhthanh.marketplace.catalog.internal.web.seller.request.VariantReplaceRequest;
import com.trinhthanh.marketplace.catalog.internal.web.seller.request.VariantRequest;
import com.trinhthanh.marketplace.catalog.internal.web.seller.response.OptionResponse;
import com.trinhthanh.marketplace.catalog.internal.web.seller.response.ProductDetailResponse;
import com.trinhthanh.marketplace.catalog.internal.web.seller.response.ProductSummaryResponse;
import com.trinhthanh.marketplace.catalog.internal.web.seller.response.VariantResponse;
import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.idempotency.Idempotent;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Products. The Shop is always resolved from the caller, never from the request (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/seller/products")
class ProductController {

    private final ProductService products;
    private final ProductQueryService queries;
    private final ProductOptionService optionService;
    private final VariantService variantService;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    ProductController(
            ProductService products,
            ProductQueryService queries,
            ProductOptionService optionService,
            VariantService variantService,
            CurrentUserApi currentUser,
            ImageUrls imageUrls) {
        this.products = products;
        this.optionService = optionService;
        this.variantService = variantService;
        this.queries = queries;
        this.currentUser = currentUser;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "201", description = "The created Product, HIDDEN")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "CATALOG_CATEGORY_NOT_USABLE or MEDIA_IMAGE_NOT_USABLE",
            content = @Content)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ProductDetailResponse create(@Valid @RequestBody ProductRequest request, @Nullable IdempotentRequest key) {
        return ProductDetailResponse.from(products.create(currentUser.id(), request.details(), key), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "One page of the caller's Products")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND", content = @Content)
    @GetMapping
    OffsetPage<ProductSummaryResponse> list(
            @Valid @ParameterObject ProductListParams params, @ParameterObject OffsetPageRequest page) {
        return queries.list(currentUser.id(), params.sort().endsWith("asc"), params.status(), params.name(), page)
                .map(summary -> ProductSummaryResponse.from(summary, imageUrls));
    }

    @ApiResponse(responseCode = "200", description = "The Product")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND", content = @Content)
    @GetMapping("/{id}")
    ProductDetailResponse get(@PathVariable UUID id) {
        return ProductDetailResponse.from(queries.get(currentUser.id(), id), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The updated Product")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "CATALOG_CATEGORY_NOT_USABLE, MEDIA_IMAGE_NOT_USABLE or CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE",
            content = @Content)
    @Idempotent
    @PutMapping("/{id}")
    ProductDetailResponse replace(@PathVariable UUID id, @Valid @RequestBody ProductRequest request) {
        return ProductDetailResponse.from(products.replace(currentUser.id(), id, request.details()), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The Product, ACTIVE (unchanged if it already was)")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "CATALOG_PRODUCT_NOT_PUBLISHABLE: no Variant, no Image or the Shop is not active",
            content = @Content)
    @Idempotent
    @PostMapping("/{id}/publish")
    ProductDetailResponse publish(@PathVariable UUID id) {
        return ProductDetailResponse.from(products.publish(currentUser.id(), id), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The Product, HIDDEN (unchanged if it already was)")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND", content = @Content)
    @ApiResponse(responseCode = "409", description = "CATALOG_PRODUCT_ARCHIVED", content = @Content)
    @Idempotent
    @PostMapping("/{id}/hide")
    ProductDetailResponse hide(@PathVariable UUID id) {
        return ProductDetailResponse.from(products.hide(currentUser.id(), id), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The Product, ARCHIVED for good (unchanged if it already was)")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND", content = @Content)
    @Idempotent
    @PostMapping("/{id}/archive")
    ProductDetailResponse archive(@PathVariable UUID id) {
        return ProductDetailResponse.from(products.archive(currentUser.id(), id), imageUrls);
    }

    @ApiResponse(responseCode = "201", description = "The created Option")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "409",
            description =
                    "CATALOG_OPTIONS_LOCKED: the Product already has a Variant; CATALOG_OPTION_NAME_TAKEN: the Product has an Option of this name",
            content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "CATALOG_LIMIT_EXCEEDED: the Product already has 3 Options",
            content = @Content)
    @Idempotent
    @PostMapping("/{id}/options")
    @ResponseStatus(HttpStatus.CREATED)
    OptionResponse createOption(@PathVariable UUID id, @Valid @RequestBody OptionRequest request) {
        return OptionResponse.from(optionService.create(currentUser.id(), id, request.name(), request.values()));
    }

    @ApiResponse(responseCode = "201", description = "The created Variant")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED or MALFORMED_REQUEST", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "CATALOG_SKU_TAKEN or CATALOG_COMBINATION_TAKEN",
            content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "CATALOG_COMBINATION_INVALID, CATALOG_LIMIT_EXCEEDED or MEDIA_IMAGE_NOT_USABLE",
            content = @Content)
    @Idempotent
    @PostMapping("/{id}/variants")
    @ResponseStatus(HttpStatus.CREATED)
    VariantResponse createVariant(@PathVariable UUID id, @Valid @RequestBody VariantRequest request) {
        return VariantResponse.from(variantService.create(currentUser.id(), id, request.details()), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The updated Variant")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED or MALFORMED_REQUEST", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "CATALOG_SKU_TAKEN or INVENTORY_ON_HAND_BELOW_RESERVED",
            content = @Content)
    @ApiResponse(responseCode = "422", description = "MEDIA_IMAGE_NOT_USABLE", content = @Content)
    @Idempotent
    @PutMapping("/{id}/variants/{variantId}")
    VariantResponse replaceVariant(
            @PathVariable UUID id, @PathVariable UUID variantId, @Valid @RequestBody VariantReplaceRequest request) {
        return VariantResponse.from(
                variantService.replace(currentUser.id(), id, variantId, request.details()), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The updated Option")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "409",
            description =
                    "CATALOG_OPTION_VALUE_IN_USE: a Variant uses a value the request leaves out; CATALOG_OPTION_NAME_TAKEN: the Product has another Option of this name",
            content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "CATALOG_OPTION_VALUE_UNKNOWN: a value id is not the Option's, or is repeated",
            content = @Content)
    @Idempotent
    @PutMapping("/{id}/options/{optionId}")
    OptionResponse replaceOption(
            @PathVariable UUID id, @PathVariable UUID optionId, @Valid @RequestBody OptionEditRequest request) {
        return OptionResponse.from(
                optionService.replace(currentUser.id(), id, optionId, request.name(), request.edits()));
    }

    @ApiResponse(responseCode = "204", description = "The Option and its values are deleted")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "CATALOG_OPTIONS_LOCKED: the Product already has a Variant",
            content = @Content)
    @Idempotent
    @DeleteMapping("/{id}/options/{optionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteOption(@PathVariable UUID id, @PathVariable UUID optionId) {
        optionService.delete(currentUser.id(), id, optionId);
    }

    @ApiResponse(responseCode = "204", description = "The Variant and its Stock are deleted")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "CATALOG_VARIANT_PUBLISHED: the Product has been published",
            content = @Content)
    @Idempotent
    @DeleteMapping("/{id}/variants/{variantId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteVariant(@PathVariable UUID id, @PathVariable UUID variantId) {
        variantService.delete(currentUser.id(), id, variantId);
    }
}
