package com.example.demo.engagement.validator;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.engagement.repository.ReviewRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewValidatorTest {
    @Mock
    private ReviewRepository reviewRepository;

    @InjectMocks
    private ReviewValidator validator;

    @Test
    void validateNotReviewed_shouldAllowOrderItem_whenReviewDoesNotExist() {
        assertDoesNotThrow(() -> validator.validateNotReviewed(9L));
    }

    @Test
    void validateNotReviewed_shouldRejectOrderItem_whenReviewAlreadyExists() {
        when(reviewRepository.existsByOrderItemId(9L)).thenReturn(true);

        assertThrows(BusinessConflictException.class, () -> validator.validateNotReviewed(9L));
    }
}
