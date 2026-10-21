package com.example.demo.engagement.dto.response;

import com.example.demo.user.dto.response.UserSummaryResponse;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ReviewResponse {

    private Long id;
    private Integer rating;
    private String comment;
    private LocalDateTime createdAt;
    private Long orderItemId;
    private Long userId;
    private UserSummaryResponse author;
    private Long productId;
    private String productName;
    private String variantOptions;
    private List<String> imageUrls;
}
