package com.example.demo.engagement.converter;

import com.example.demo.catalog.converter.ProductConverter;
import com.example.demo.engagement.dto.response.WishlistResponse;
import com.example.demo.engagement.entity.Wishlist;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class WishlistConverter {
    private final ProductConverter productConverter;

    public WishlistConverter(ProductConverter productConverter) {
        this.productConverter = productConverter;
    }

    public WishlistResponse toResponse(Wishlist wishlist) {
        WishlistResponse response = new WishlistResponse();
        response.setId(wishlist.getId());
        response.setAddedAt(wishlist.getAddedAt());
        response.setUserId(wishlist.getUser() == null ? null : wishlist.getUser().getId());
        response.setProduct(
                wishlist.getProduct() == null
                        ? null
                        : productConverter.toResponse(wishlist.getProduct())
        );
        return response;
    }

    public List<WishlistResponse> toResponseList(List<Wishlist> wishlists) {
        return wishlists.stream().map(this::toResponse).toList();
    }
}
