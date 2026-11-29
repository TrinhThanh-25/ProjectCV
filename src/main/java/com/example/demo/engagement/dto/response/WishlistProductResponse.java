package com.example.demo.engagement.dto.response;

import com.example.demo.catalog.dto.response.ProductCardResponse;

import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class WishlistProductResponse extends ProductCardResponse {
    private boolean purchasable;
    private List<String> unavailabilityReasons;
}
