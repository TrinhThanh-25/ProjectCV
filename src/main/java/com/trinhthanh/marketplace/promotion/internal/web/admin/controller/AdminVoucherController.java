package com.trinhthanh.marketplace.promotion.internal.web.admin.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.promotion.internal.service.VoucherQueryService;
import com.trinhthanh.marketplace.promotion.internal.service.VoucherService;
import com.trinhthanh.marketplace.promotion.internal.web.admin.request.PlatformVoucherEditRequest;
import com.trinhthanh.marketplace.promotion.internal.web.admin.request.PlatformVoucherRequest;
import com.trinhthanh.marketplace.promotion.internal.web.admin.response.VoucherResponse;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** An Admin's Platform vouchers. Every route under {@code /api/v1/admin} needs {@code ADMIN} (SecurityConfiguration). */
@RestController
@RequestMapping("/api/v1/admin/platform-vouchers")
class AdminVoucherController {

    private final VoucherService vouchers;
    private final VoucherQueryService queries;
    private final CurrentUserApi currentUser;

    AdminVoucherController(VoucherService vouchers, VoucherQueryService queries, CurrentUserApi currentUser) {
        this.vouchers = vouchers;
        this.queries = queries;
        this.currentUser = currentUser;
    }

    @ApiResponse(responseCode = "201", description = "The created Voucher, with a usedCount of 0")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not an Admin", content = @Content)
    @ApiResponse(responseCode = "409", description = "PROMOTION_CODE_TAKEN", content = @Content)
    @ApiResponse(responseCode = "422", description = "IDEMPOTENCY_KEY_PAYLOAD_MISMATCH", content = @Content)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    VoucherResponse create(@Valid @RequestBody PlatformVoucherRequest request, @Nullable IdempotentRequest key) {
        return VoucherResponse.from(
                vouchers.createPlatform(currentUser.id(), request.kind(), request.code(), request.details(), key));
    }

    @ApiResponse(responseCode = "200", description = "One page of Platform vouchers, newest first")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: a page or size out of range",
            content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not an Admin", content = @Content)
    @GetMapping
    OffsetPage<VoucherResponse> list(@ParameterObject OffsetPageRequest page) {
        return queries.listPlatform(page).map(VoucherResponse::from);
    }

    @ApiResponse(responseCode = "200", description = "The Voucher")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not an Admin", content = @Content)
    @ApiResponse(responseCode = "404", description = "PROMOTION_VOUCHER_NOT_FOUND", content = @Content)
    @GetMapping("/{id}")
    VoucherResponse detail(@PathVariable UUID id) {
        return VoucherResponse.from(queries.platform(id));
    }

    @ApiResponse(responseCode = "200", description = "The Voucher with its new terms")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not an Admin", content = @Content)
    @ApiResponse(responseCode = "404", description = "PROMOTION_VOUCHER_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "PROMOTION_VOUCHER_DEACTIVATED, PROMOTION_TERMS_LOCKED (a used voucher's money terms)"
                    + " or CONCURRENT_MODIFICATION",
            content = @Content)
    @ApiResponse(responseCode = "422", description = "PROMOTION_USAGE_LIMIT_BELOW_USED", content = @Content)
    @PutMapping("/{id}")
    VoucherResponse edit(@PathVariable UUID id, @Valid @RequestBody PlatformVoucherEditRequest request) {
        return VoucherResponse.from(vouchers.editPlatform(id, request.details()));
    }

    @ApiResponse(responseCode = "204", description = "The Voucher is deactivated, also when it already was")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not an Admin", content = @Content)
    @ApiResponse(responseCode = "404", description = "PROMOTION_VOUCHER_NOT_FOUND", content = @Content)
    @PostMapping("/{id}/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deactivate(@PathVariable UUID id) {
        vouchers.deactivatePlatform(id);
    }
}
