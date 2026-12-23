package com.trinhthanh.marketplace.storefront.internal.web.buyer.controller;

import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import com.trinhthanh.marketplace.storefront.internal.service.ProductCursor;
import com.trinhthanh.marketplace.storefront.internal.service.ProductListFilter;
import com.trinhthanh.marketplace.storefront.internal.service.ProductListQueryService;
import com.trinhthanh.marketplace.storefront.internal.web.buyer.request.ProductListParams;
import com.trinhthanh.marketplace.storefront.internal.web.buyer.response.ProductCardResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.Set;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.MethodParameter;
import org.springframework.util.ReflectionUtils;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The public Product list: anyone reads it, signed in or not. */
@RestController
@RequestMapping("/api/v1/products")
class ProductListController {

    /** The only query parameters of this list; any other name is refused, so a typo never shows the wrong list. */
    private static final Set<String> PARAMETERS =
            Set.of("category", "minPrice", "maxPrice", "shop", "inStock", "sort", "cursor", "size");

    /** The handler method, which {@link MethodArgumentNotValidException} wants to name. */
    private static final Method LIST = Objects.requireNonNull(ReflectionUtils.findMethod(
            ProductListController.class,
            "list",
            HttpServletRequest.class,
            ProductListParams.class,
            KeysetPageRequest.class));

    private final ProductListQueryService lists;
    private final ImageUrls imageUrls;

    ProductListController(ProductListQueryService lists, ImageUrls imageUrls) {
        this.lists = lists;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "200", description = "One page of cards, newest first unless sorted")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: an unknown parameter, sort or cursor, or a reversed price range",
            content = @Content)
    @GetMapping
    KeysetPage<ProductCardResponse> list(
            HttpServletRequest request,
            @Valid @ParameterObject ProductListParams params,
            @ParameterObject KeysetPageRequest page)
            throws MethodArgumentNotValidException {
        for (String name : request.getParameterMap().keySet()) {
            if (!PARAMETERS.contains(name)) {
                throw refused(name, "is not a parameter of this list");
            }
        }
        ProductListFilter filter = params.filter();
        BigDecimal min = filter.minPrice();
        BigDecimal max = filter.maxPrice();
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw refused("minPrice", "must not be above maxPrice");
        }
        String cursor = page.cursor();
        if (cursor != null) {
            try {
                ProductCursor.decode(cursor, filter.sort());
            } catch (IllegalArgumentException e) {
                throw refused("cursor", "is not a cursor of this sort");
            }
        }
        return lists.list(filter, page).map(card -> ProductCardResponse.from(card, imageUrls));
    }

    /** Answered like any other bad parameter: 400 {@code VALIDATION_FAILED} with the field in {@code errors[]}. */
    private static MethodArgumentNotValidException refused(String field, String message) {
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "params");
        result.addError(new FieldError("params", field, message));
        return new MethodArgumentNotValidException(new MethodParameter(LIST, 1), result);
    }
}
