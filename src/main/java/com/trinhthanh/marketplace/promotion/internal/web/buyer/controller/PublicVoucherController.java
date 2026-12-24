package com.trinhthanh.marketplace.promotion.internal.web.buyer.controller;

import com.trinhthanh.marketplace.promotion.internal.service.VoucherCursor;
import com.trinhthanh.marketplace.promotion.internal.service.VoucherQueryService;
import com.trinhthanh.marketplace.promotion.internal.web.buyer.request.VoucherListParams;
import com.trinhthanh.marketplace.promotion.internal.web.buyer.response.PublicVoucherResponse;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.lang.reflect.Method;
import java.util.Objects;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.MethodParameter;
import org.springframework.util.ReflectionUtils;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** The public voucher lists: anyone reads them, signed in or not. */
@RestController
class PublicVoucherController {

    /** The handler method, which {@link MethodArgumentNotValidException} wants to name. */
    private static final Method GLOBAL = Objects.requireNonNull(ReflectionUtils.findMethod(
            PublicVoucherController.class, "global", VoucherListParams.class, KeysetPageRequest.class));

    private final VoucherQueryService queries;

    PublicVoucherController(VoucherQueryService queries) {
        this.queries = queries;
    }

    @ApiResponse(responseCode = "200", description = "One page of global Platform vouchers, soonest-ending first")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: a bad availability, size or cursor",
            content = @Content)
    @GetMapping("/api/v1/vouchers")
    KeysetPage<PublicVoucherResponse> global(
            @Valid @ParameterObject VoucherListParams params, @ParameterObject KeysetPageRequest page)
            throws MethodArgumentNotValidException {
        checkCursor(page);
        return queries.listGlobal(params.upcoming(), page).map(PublicVoucherResponse::from);
    }

    @ApiResponse(responseCode = "200", description = "One page of the Shop's vouchers, soonest-ending first")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: a bad availability, size or cursor",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND: unknown or inactive", content = @Content)
    @GetMapping("/api/v1/shops/{slug}/vouchers")
    KeysetPage<PublicVoucherResponse> ofShop(
            @PathVariable String slug,
            @Valid @ParameterObject VoucherListParams params,
            @ParameterObject KeysetPageRequest page)
            throws MethodArgumentNotValidException {
        checkCursor(page);
        return queries.listOfShop(slug, params.upcoming(), page).map(PublicVoucherResponse::from);
    }

    /** A cursor that does not decode is answered like any other bad parameter: 400 {@code VALIDATION_FAILED}. */
    private static void checkCursor(KeysetPageRequest page) throws MethodArgumentNotValidException {
        String cursor = page.cursor();
        if (cursor == null) {
            return;
        }
        try {
            VoucherCursor.decode(cursor);
        } catch (IllegalArgumentException e) {
            BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "page");
            result.addError(new FieldError("page", "cursor", "is not a cursor"));
            throw new MethodArgumentNotValidException(new MethodParameter(GLOBAL, 1), result);
        }
    }
}
