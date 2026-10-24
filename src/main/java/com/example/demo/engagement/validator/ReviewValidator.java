package com.example.demo.engagement.validator;

import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.engagement.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReviewValidator {
    private final ReviewRepository reviewRepository;

    public void validateNotReviewed(Long orderItemId) {
        if (reviewRepository.existsByOrderItemId(orderItemId)) {
            throw new BusinessConflictException("Order item already reviewed");
        }
    }
}
