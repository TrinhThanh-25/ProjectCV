package com.example.demo.engagement.dto.response;

import com.example.demo.catalog.dto.response.ProductResponse;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WishlistResponse {
    private Long id;
    private LocalDateTime addedAt;
    private Long userId;
    private ProductResponse product;
}
