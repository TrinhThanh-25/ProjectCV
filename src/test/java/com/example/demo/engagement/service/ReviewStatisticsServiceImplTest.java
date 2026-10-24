package com.example.demo.engagement.service;

import static com.example.demo.testdata.common.StatisticsTestData.ratingStatistics;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.engagement.repository.RatingStatistics;
import com.example.demo.engagement.repository.ReviewRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewStatisticsServiceImplTest {

    @Mock
    ReviewRepository reviewRepository;

    @InjectMocks
    ReviewStatisticsServiceImpl service;

    @ParameterizedTest(name = "aggregated product rating={0} → response={1}")
    @CsvSource(value = { "NULL, 0.0", "4.5, 4.5" }, nullValues = "NULL")
    void getProductRating_shouldReturnRatingWithZeroDefault(Double rating, double expected) {
        when(reviewRepository.findProductStatistics(List.of(3L))).thenReturn(
            rating == null ? List.of() : List.of(ratingStatistics(3L, rating, 2L))
        );

        assertThat(service.getProductRating(3L)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "aggregated shop rating={0} → response={1}")
    @CsvSource(value = { "NULL, 0.0", "4.0, 4.0" }, nullValues = "NULL")
    void getShopRating_shouldReturnRatingWithZeroDefault(Double rating, double expected) {
        when(reviewRepository.findShopStatistics(List.of(2L))).thenReturn(
            rating == null ? List.of() : List.of(ratingStatistics(2L, rating, 3L))
        );

        assertThat(service.getShopRating(2L)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "product review count={0}")
    @CsvSource({ "0", "2" })
    void getProductReviewCount_shouldReturnCountWithZeroDefault(long count) {
        when(reviewRepository.findProductStatistics(List.of(3L))).thenReturn(
            count == 0 ? List.of() : List.of(ratingStatistics(3L, 4.5, count))
        );

        assertThat(service.getProductReviewCount(3L)).isEqualTo(count);
    }

    @ParameterizedTest(name = "shop review count={0}")
    @CsvSource({ "0", "3" })
    void getShopReviewCount_shouldReturnCountWithZeroDefault(long count) {
        when(reviewRepository.findShopStatistics(List.of(2L))).thenReturn(
            count == 0 ? List.of() : List.of(ratingStatistics(2L, 4.0, count))
        );

        assertThat(service.getShopReviewCount(2L)).isEqualTo(count);
    }

    @Test
    void getProductStatistics_shouldAssociateAggregatesByProductId() {
        RatingStatistics statistics = ratingStatistics(3L, 4.5, 2L);
        when(reviewRepository.findProductStatistics(List.of(3L, 4L))).thenReturn(List.of(statistics));

        assertThat(service.getProductStatistics(List.of(3L, 4L))).hasSize(1).containsEntry(3L, statistics);
    }

    @Test
    void getShopStatistics_shouldAssociateAggregatesByShopId() {
        RatingStatistics statistics = ratingStatistics(2L, 4.0, 3L);
        when(reviewRepository.findShopStatistics(List.of(2L, 3L))).thenReturn(List.of(statistics));

        assertThat(service.getShopStatistics(List.of(2L, 3L))).hasSize(1).containsEntry(2L, statistics);
    }

    @Test
    void getProductStatistics_shouldAvoidQueries_whenIdsAreEmpty() {
        assertThat(service.getProductStatistics(List.of())).isEmpty();
        verifyNoInteractions(reviewRepository);
    }

    @Test
    void getShopStatistics_shouldAvoidQueries_whenIdsAreEmpty() {
        assertThat(service.getShopStatistics(List.of())).isEmpty();
        verifyNoInteractions(reviewRepository);
    }
}
