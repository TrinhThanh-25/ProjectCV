package com.trinhthanh.marketplace.engagement.internal.web.buyer.controller;

import com.trinhthanh.marketplace.engagement.internal.service.WishlistCursor;
import com.trinhthanh.marketplace.engagement.internal.service.WishlistItemView;
import com.trinhthanh.marketplace.engagement.internal.service.WishlistQueryService;
import com.trinhthanh.marketplace.engagement.internal.service.WishlistService;
import com.trinhthanh.marketplace.engagement.internal.web.buyer.response.SavedResponse;
import com.trinhthanh.marketplace.engagement.internal.web.buyer.response.WishlistItemResponse;
import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.lang.reflect.Method;
import java.util.Objects;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.util.ReflectionUtils;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Wishlist. Only the caller's own items are ever reachable (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/wishlist")
class WishlistController {

    /** The handler method, which {@link MethodArgumentNotValidException} wants to name. */
    private static final Method LIST = Objects.requireNonNull(
            ReflectionUtils.findMethod(WishlistController.class, "list", KeysetPageRequest.class));

    private final WishlistService wishlist;
    private final WishlistQueryService queries;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    WishlistController(
            WishlistService wishlist, WishlistQueryService queries, CurrentUserApi currentUser, ImageUrls imageUrls) {
        this.wishlist = wishlist;
        this.queries = queries;
        this.currentUser = currentUser;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "200", description = "One page of saved Products, newest saved first")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: a size out of range or a bad cursor",
            content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping
    KeysetPage<WishlistItemResponse> list(@ParameterObject KeysetPageRequest page)
            throws MethodArgumentNotValidException {
        String cursor = page.cursor();
        if (cursor != null) {
            try {
                WishlistCursor.decode(cursor);
            } catch (IllegalArgumentException e) {
                BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "page");
                result.addError(new FieldError("page", "cursor", "is not a cursor"));
                throw new MethodArgumentNotValidException(new MethodParameter(LIST, 0), result);
            }
        }
        KeysetPage<WishlistItemView> views = queries.list(currentUser.id(), page);
        return views.map(view -> WishlistItemResponse.from(view, imageUrls));
    }

    @ApiResponse(responseCode = "204", description = "The Product is saved, or already was")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(
            responseCode = "404",
            description = "ENGAGEMENT_PRODUCT_NOT_FOUND: unknown, hidden, archived or of an inactive Shop",
            content = @Content)
    @PutMapping("/products/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@PathVariable UUID productId) {
        wishlist.add(currentUser.id(), productId);
    }

    @ApiResponse(responseCode = "204", description = "The Product is not on the Wishlist, whether it was or not")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @DeleteMapping("/products/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable UUID productId) {
        wishlist.remove(currentUser.id(), productId);
    }

    @ApiResponse(responseCode = "200", description = "Whether the caller saved the Product; false for an unknown one")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping("/products/{productId}")
    SavedResponse saved(@PathVariable UUID productId) {
        return new SavedResponse(queries.isSaved(currentUser.id(), productId));
    }
}
