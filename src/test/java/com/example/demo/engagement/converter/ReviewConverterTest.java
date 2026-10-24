package com.example.demo.engagement.converter;

import static com.example.demo.testdata.catalog.ProductTestData.variant;
import static com.example.demo.testdata.engagement.EngagementTestData.reviewRequest;
import static com.example.demo.testdata.media.ImageUploadTestData.image;
import static com.example.demo.testdata.user.UserTestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.entity.Review;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.user.converter.UserConverter;
import com.example.demo.user.dto.response.UserSummaryResponse;
import com.example.demo.user.entity.User;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewConverterTest {

    @Mock
    private UserConverter userConverter;

    @InjectMocks
    private ReviewConverter converter;

    private final Instant time = Instant.parse("2025-01-01T05:00:00Z");

    @Test
    void toEntity_shouldMapScalarsAndLeaveImageResolutionToService() {
        ReviewRequest request = request();
        ArrayList<Long> images = new ArrayList<>(List.of(20L, 21L));
        request.setImageIds(images);

        Review result = converter.toEntity(request);

        assertThat(result.getRating()).isEqualTo(4);
        assertThat(result.getComment()).isEqualTo("Good");
        assertThat(result.getImages()).isEmpty();
        assertThat(result.getId()).isNull();
        assertThat(result.getUser()).isNull();
        assertThat(result.getOrderItem()).isNull();
        assertThat(result.getCreatedAt()).isNull();

        images.add(22L);

        assertThat(result.getImages()).isEmpty();
    }

    @ParameterizedTest(name = "images={0}")
    @NullAndEmptySource
    void toEntity_shouldDefaultImagesToEmpty_whenImagesAreMissingOrEmpty(List<Long> images) {
        ReviewRequest request = request();
        request.setImageIds(images);

        assertThat(converter.toEntity(request).getImages()).isEmpty();
    }

    @Test
    void toResponse_shouldMapAllReviewFieldsAuthorAndHistoricalProductSnapshots() {
        User author = user();
        UserSummaryResponse authorResponse = new UserSummaryResponse();
        authorResponse.setId(1L);
        authorResponse.setUsername("alice");
        authorResponse.setProfileImageId(22L);
        OrderItem item = OrderItem.builder()
            .id(7L)
            .productVariant(variant())
            .productNameSnapshot("Historical product")
            .variantOptionsSnapshot("Historical options")
            .build();
        ArrayList<ImageUpload> images = new ArrayList<>(List.of(image(20L), image(21L)));
        Review review = Review.builder()
            .id(9L)
            .rating(4)
            .comment("Good")
            .createdAt(time)
            .user(author)
            .orderItem(item)
            .images(images)
            .build();
        when(userConverter.toSummaryResponse(author)).thenReturn(authorResponse);

        ReviewResponse result = converter.toResponse(review);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                ReviewResponse.builder()
                    .id(9L)
                    .rating(4)
                    .comment("Good")
                    .createdAt(time)
                    .userId(1L)
                    .author(authorResponse)
                    .orderItemId(7L)
                    .productId(3L)
                    .productName("Historical product")
                    .variantOptions("Historical options")
                    .imageIds(List.of(20L, 21L))
                    .build()
            );

        images.clear();

        assertThat(result.getImageIds()).containsExactly(20L, 21L);
    }

    @Test
    void toResponse_shouldKeepSnapshotsAndOmitProductId_whenVariantIsMissing() {
        Review review = Review.builder()
            .orderItem(
                OrderItem.builder()
                    .id(7L)
                    .productNameSnapshot("Historical product")
                    .variantOptionsSnapshot("Historical options")
                    .build()
            )
            .build();

        ReviewResponse result = converter.toResponse(review);

        assertThat(result.getProductId()).isNull();
        assertThat(result.getOrderItemId()).isEqualTo(7L);
        assertThat(result.getProductName()).isEqualTo("Historical product");
        assertThat(result.getVariantOptions()).isEqualTo("Historical options");
    }

    @Test
    void toResponse_shouldOmitProductId_whenVariantProductIsMissing() {
        ProductVariant variant = variant();
        variant.setProduct(null);
        Review review = Review.builder()
            .orderItem(
                OrderItem.builder()
                    .id(7L)
                    .productVariant(variant)
                    .productNameSnapshot("Historical product")
                    .build()
            )
            .build();

        ReviewResponse result = converter.toResponse(review);

        assertThat(result.getProductId()).isNull();
        assertThat(result.getOrderItemId()).isEqualTo(7L);
        assertThat(result.getProductName()).isEqualTo("Historical product");
    }

    @Test
    void toResponseList_shouldMapEachReviewInInputOrder() {
        Review first = Review.builder().id(9L).rating(4).comment("First").createdAt(time).build();
        Review second = Review.builder()
            .id(2L)
            .rating(5)
            .comment("Second")
            .createdAt(time.plus(1, ChronoUnit.DAYS))
            .build();

        List<ReviewResponse> result = converter.toResponseList(List.of(first, second));

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    ReviewResponse.builder()
                        .id(9L)
                        .rating(4)
                        .comment("First")
                        .createdAt(time)
                        .imageIds(List.of())
                        .build(),
                    ReviewResponse.builder()
                        .id(2L)
                        .rating(5)
                        .comment("Second")
                        .createdAt(time.plus(1, ChronoUnit.DAYS))
                        .imageIds(List.of())
                        .build()
                )
            );
    }

    @Test
    void toResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toResponseList(List.of())).isEmpty();
    }

    @Test
    void updateEntity_shouldReplaceScalarsWithoutChangingOwnershipOrImageLinks() {
        Review review = Review.builder()
            .id(9L)
            .user(user())
            .createdAt(time)
            .orderItem(OrderItem.builder().id(7L).build())
            .rating(1)
            .comment("Old")
            .build();
        ReviewRequest request = request();
        ArrayList<Long> images = new ArrayList<>(List.of(23L));
        request.setImageIds(images);
        User owner = review.getUser();
        OrderItem orderItem = review.getOrderItem();

        converter.updateEntity(request, review);

        assertThat(review.getRating()).isEqualTo(4);
        assertThat(review.getComment()).isEqualTo("Good");
        assertThat(review.getImages()).isEmpty();
        assertThat(review.getId()).isEqualTo(9L);
        assertThat(review.getUser()).isSameAs(owner);
        assertThat(review.getOrderItem()).isSameAs(orderItem);
        assertThat(review.getCreatedAt()).isEqualTo(time);

        images.clear();

        assertThat(review.getImages()).isEmpty();
    }

    @ParameterizedTest(name = "replacement images={0}")
    @NullAndEmptySource
    void updateEntity_shouldPreserveImageLinks_whenRequestImagesAreMissingOrEmpty(List<Long> images) {
        ImageUpload existing = image(20L);
        Review review = Review.builder().images(List.of(existing)).build();
        ReviewRequest request = request();
        request.setImageIds(images);

        converter.updateEntity(request, review);

        assertThat(review.getImages()).containsExactly(existing);
    }

    private ReviewRequest request() {
        return reviewRequest();
    }
}
