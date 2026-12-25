package com.trinhthanh.marketplace.review.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.review.internal.service.PendingReviewCursor;
import com.trinhthanh.marketplace.review.internal.service.PendingReviewQueryService;
import com.trinhthanh.marketplace.review.internal.service.PendingReviewView;
import com.trinhthanh.marketplace.review.internal.web.buyer.response.PendingReviewResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.lang.reflect.Method;
import java.util.Objects;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.MethodParameter;
import org.springframework.util.ReflectionUtils;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Pending reviews. Only the caller's own are ever reachable (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/pending-reviews")
class PendingReviewController {

    /** The handler method, which {@link MethodArgumentNotValidException} wants to name. */
    private static final Method LIST = Objects.requireNonNull(
            ReflectionUtils.findMethod(PendingReviewController.class, "list", KeysetPageRequest.class));

    private final PendingReviewQueryService queries;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    PendingReviewController(PendingReviewQueryService queries, CurrentUserApi currentUser, ImageUrls imageUrls) {
        this.queries = queries;
        this.currentUser = currentUser;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(
            responseCode = "200",
            description = "One page of Order items the caller can still review, soonest deadline first")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: a size out of range or a bad cursor",
            content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping
    KeysetPage<PendingReviewResponse> list(@ParameterObject KeysetPageRequest page)
            throws MethodArgumentNotValidException {
        String cursor = page.cursor();
        if (cursor != null) {
            try {
                PendingReviewCursor.decode(cursor);
            } catch (IllegalArgumentException e) {
                BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "page");
                result.addError(new FieldError("page", "cursor", "is not a cursor"));
                throw new MethodArgumentNotValidException(new MethodParameter(LIST, 0), result);
            }
        }
        KeysetPage<PendingReviewView> views = queries.list(currentUser.id(), page);
        return views.map(view -> PendingReviewResponse.from(view, imageUrls));
    }
}
