package com.example.demo.engagement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.example.demo.engagement.repository.ReviewRepository;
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
        when(reviewRepository.findAverageRatingByProductId(3L)).thenReturn(rating);

        assertThat(service.getProductRating(3L)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "aggregated shop rating={0} → response={1}")
    @CsvSource(value = { "NULL, 0.0", "4.0, 4.0" }, nullValues = "NULL")
    void getShopRating_shouldReturnRatingWithZeroDefault(Double rating, double expected) {
        when(reviewRepository.findAverageRatingByShopId(2L)).thenReturn(rating);

        assertThat(service.getShopRating(2L)).isEqualTo(expected);
    }
}
