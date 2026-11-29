package com.example.demo.engagement.controller;

import static com.example.demo.testdata.engagement.EngagementTestData.reviewRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.config.IdempotencyControllerTestSupport;
import com.example.demo.idempotency.response.SnapshotSerializer;
import org.springframework.context.annotation.Import;
import com.example.demo.engagement.application.ReviewCommandApplicationService;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.service.ReviewService;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@Import({ReviewCommandApplicationService.class, SnapshotSerializer.class})
@WebMvcTest(OrderItemReviewController.class)
class OrderItemReviewControllerTest extends IdempotencyControllerTestSupport {

    @MockitoBean
    ReviewService reviewService;

    @Test
    void createReview_shouldReturnOkAndBindReviewRequest() throws Exception {
        ReviewRequest request = reviewRequest(5, "Good", List.of(20L, 21L));
        ReviewResponse response = new ReviewResponse();
        response.setRating(5);
        response.setComment("Good");
        response.setImageIds(List.of(20L, 21L));
        when(
            reviewService.createReview(eq(1L), eq(6L), eq(9L), any(ReviewRequest.class))
        ).thenReturn(response);
        mvc.perform(
            post("/api/me/orders/6/items/9/review")
                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rating").value(5))
            .andExpect(jsonPath("$.comment").value("Good"))
            .andExpect(jsonPath("$.imageIds[0]").value(20L))
            .andExpect(jsonPath("$.imageIds[1]").value(21L))
            .andExpect(jsonPath("$.imageUrls").doesNotExist());
        ArgumentCaptor<ReviewRequest> captor = ArgumentCaptor.forClass(ReviewRequest.class);

        verify(reviewService).createReview(eq(1L), eq(6L), eq(9L), captor.capture());

        assertThat(captor.getValue().getRating()).isEqualTo(5);
        assertThat(captor.getValue().getComment()).isEqualTo("Good");
        assertThat(captor.getValue().getImageIds()).containsExactly(20L, 21L);
    }

    @ParameterizedTest(name = "invalid image IDs={0}")
    @MethodSource("invalidImageIds")
    void createReview_shouldReturnBadRequest_whenImageIdsViolateConstraints(List<Long> imageIds)
        throws Exception {
        ReviewRequest request = reviewRequest(5, null, imageIds);

        mvc.perform(post("/api/me/orders/6/items/9/review")
                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(reviewService);
    }

    private static Stream<List<Long>> invalidImageIds() {
        return Stream.of(List.of(0L), List.of(-1L), Arrays.asList((Long) null),
            List.of(1L, 2L, 3L, 4L, 5L, 6L,
                7L, 8L, 9L, 10L, 11L));
    }

    @ParameterizedTest(name = "rating={0} → HTTP 400 without creating review")
    @ValueSource(ints = { 0, 6 })
    void createReview_shouldReturnBadRequest_whenRatingIsOutsideAllowedRange(int rating)
        throws Exception {
        ReviewRequest request = reviewRequest(rating, null, null);
        mvc.perform(
            post("/api/me/orders/6/items/9/review")
                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(reviewService);
    }

    @Test
    void createReview_shouldReturnConflict_whenReviewAlreadyExists() throws Exception {
        ReviewRequest request = reviewRequest(5, null, null);
        when(reviewService.createReview(eq(1L), eq(6L), eq(9L), any())).thenThrow(
            new BusinessConflictException("Reviewed")
        );
        mvc.perform(
            post("/api/me/orders/6/items/9/review")
                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Reviewed"));
    }

    @Test
    void updateReview_shouldReturnOkForAuthenticatedOrderItem() throws Exception {
        ReviewRequest request = reviewRequest(5, "Good", null);
        ReviewResponse response = new ReviewResponse();
        response.setRating(5);
        when(
            reviewService.updateReviewForOrderItem(eq(1L), eq(6L), eq(9L), any(ReviewRequest.class))
        ).thenReturn(response);
        mvc.perform(
            put("/api/me/orders/6/items/9/review")
                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rating").value(5));

        verify(reviewService).updateReviewForOrderItem(
            eq(1L),
            eq(6L),
            eq(9L),
            argThat(bound -> bound.getRating() == 5 && "Good".equals(bound.getComment()))
        );
    }
}
