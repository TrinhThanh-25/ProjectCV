package com.trinhthanh.marketplace.engagement.internal.web.buyer.controller;

import com.trinhthanh.marketplace.engagement.internal.service.FollowedShopView;
import com.trinhthanh.marketplace.engagement.internal.service.ShopFollowQueryService;
import com.trinhthanh.marketplace.engagement.internal.service.ShopFollowService;
import com.trinhthanh.marketplace.engagement.internal.service.TimeIdCursor;
import com.trinhthanh.marketplace.engagement.internal.web.buyer.response.FollowedShopResponse;
import com.trinhthanh.marketplace.engagement.internal.web.buyer.response.FollowingResponse;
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

/** The caller's followed Shops. Only the caller's own Follows are ever reachable (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/followed-shops")
class FollowedShopController {

    /** The handler method, which {@link MethodArgumentNotValidException} wants to name. */
    private static final Method LIST = Objects.requireNonNull(
            ReflectionUtils.findMethod(FollowedShopController.class, "list", KeysetPageRequest.class));

    private final ShopFollowService follows;
    private final ShopFollowQueryService queries;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    FollowedShopController(
            ShopFollowService follows,
            ShopFollowQueryService queries,
            CurrentUserApi currentUser,
            ImageUrls imageUrls) {
        this.follows = follows;
        this.queries = queries;
        this.currentUser = currentUser;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "200", description = "One page of followed active Shops, newest followed first")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: a size out of range or a bad cursor",
            content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping
    KeysetPage<FollowedShopResponse> list(@ParameterObject KeysetPageRequest page)
            throws MethodArgumentNotValidException {
        String cursor = page.cursor();
        if (cursor != null) {
            try {
                TimeIdCursor.decode(cursor);
            } catch (IllegalArgumentException e) {
                BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "page");
                result.addError(new FieldError("page", "cursor", "is not a cursor"));
                throw new MethodArgumentNotValidException(new MethodParameter(LIST, 0), result);
            }
        }
        KeysetPage<FollowedShopView> views = queries.list(currentUser.id(), page);
        return views.map(view -> FollowedShopResponse.from(view, imageUrls));
    }

    @ApiResponse(responseCode = "204", description = "The Shop is followed, or already was")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(
            responseCode = "404",
            description = "ENGAGEMENT_SHOP_NOT_FOUND: unknown or inactive",
            content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "ENGAGEMENT_OWN_SHOP: the Shop is the caller's own",
            content = @Content)
    @PutMapping("/{shopId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void follow(@PathVariable UUID shopId) {
        follows.follow(currentUser.id(), shopId);
    }

    @ApiResponse(responseCode = "204", description = "The Shop is not followed, whether it was or not")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @DeleteMapping("/{shopId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unfollow(@PathVariable UUID shopId) {
        follows.unfollow(currentUser.id(), shopId);
    }

    @ApiResponse(responseCode = "200", description = "Whether the caller follows the Shop; false for an unknown one")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping("/{shopId}")
    FollowingResponse following(@PathVariable UUID shopId) {
        return new FollowingResponse(queries.isFollowing(currentUser.id(), shopId));
    }
}
