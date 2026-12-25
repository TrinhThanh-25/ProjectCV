package com.trinhthanh.marketplace.review.internal.web.buyer.controller;

import com.trinhthanh.marketplace.review.internal.service.ReviewCursor;
import com.trinhthanh.marketplace.review.internal.service.ReviewQueryService;
import com.trinhthanh.marketplace.review.internal.web.buyer.response.ProductReviewResponse;
import com.trinhthanh.marketplace.review.internal.web.buyer.response.ReviewStatisticsResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.MethodParameter;
import org.springframework.util.ReflectionUtils;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** A Product's Reviews and rating statistics: anyone reads them, signed in or not, whatever the Product's or Shop's status. */
@RestController
@RequestMapping("/api/v1/products/{productId}")
class ProductReviewController {

    /** The only query parameters of the list; any other name is refused, so a typo never shows the wrong list. */
    private static final Set<String> PARAMETERS = Set.of("cursor", "size", "rating", "withImages");

    /** The handler method, which {@link MethodArgumentNotValidException} wants to name. */
    private static final Method LIST = Objects.requireNonNull(ReflectionUtils.findMethod(
            ProductReviewController.class, "list", UUID.class, HttpServletRequest.class, KeysetPageRequest.class));

    private final ReviewQueryService queries;
    private final ImageUrls imageUrls;

    ProductReviewController(ReviewQueryService queries, ImageUrls imageUrls) {
        this.queries = queries;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(
            responseCode = "200",
            description =
                    "One page of the Product's Reviews, newest first, of the chosen ratings and with photos if asked; empty for an unknown Product")
    @ApiResponse(
            responseCode = "400",
            description =
                    "VALIDATION_FAILED: an unknown parameter, a rating outside 1 to 5, a size out of range or a bad cursor",
            content = @Content)
    @GetMapping("/reviews")
    KeysetPage<ProductReviewResponse> list(
            @PathVariable UUID productId, HttpServletRequest request, @ParameterObject KeysetPageRequest page)
            throws MethodArgumentNotValidException {
        for (String name : request.getParameterMap().keySet()) {
            if (!PARAMETERS.contains(name)) {
                throw refused(name, "is not a parameter of this list");
            }
        }
        Set<Integer> ratings = new HashSet<>();
        String[] stars = request.getParameterValues("rating");
        for (String star : stars == null ? new String[0] : stars) {
            if (!star.matches("[1-5]")) {
                throw refused("rating", "must be 1 to 5");
            }
            ratings.add(Integer.parseInt(star));
        }
        String images = request.getParameter("withImages");
        if (images != null && !images.equals("true") && !images.equals("false")) {
            throw refused("withImages", "must be true or false");
        }
        String cursor = page.cursor();
        if (cursor != null) {
            try {
                ReviewCursor.decode(cursor);
            } catch (IllegalArgumentException e) {
                throw refused("cursor", "is not a cursor");
            }
        }
        return queries.ofProduct(productId, ratings, "true".equals(images), page)
                .map(item -> ProductReviewResponse.from(item, imageUrls));
    }

    @ApiResponse(
            responseCode = "200",
            description =
                    "The average, count and star counts; no average and all zeros for a Product with no Reviews or an unknown one")
    @GetMapping("/review-statistics")
    ReviewStatisticsResponse statistics(@PathVariable UUID productId) {
        return ReviewStatisticsResponse.from(queries.statistics(productId));
    }

    /** Answered like any other bad parameter: 400 {@code VALIDATION_FAILED} with the field in {@code errors[]}. */
    private static MethodArgumentNotValidException refused(String field, String message) {
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "params");
        result.addError(new FieldError("params", field, message));
        return new MethodArgumentNotValidException(new MethodParameter(LIST, 2), result);
    }
}
