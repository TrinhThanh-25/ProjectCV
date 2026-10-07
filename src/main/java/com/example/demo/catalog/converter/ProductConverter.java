package com.example.demo.catalog.converter;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductResponse;
import com.example.demo.catalog.entity.Product;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ProductConverter {

    public ProductResponse toResponse(Product product) {
        ProductResponse productResponse = new ProductResponse();
        productResponse.setId(product.getId());
        productResponse.setProductName(product.getProductName());
        productResponse.setDescription(product.getDescription());
        productResponse.setImageUrls(copyImageUrls(product));
        productResponse.setPrimaryImageUrl(getPrimaryImageUrl(product));
        productResponse.setProductStatus(product.getProductStatus());
        productResponse.setShopId(product.getShop() == null ? null : product.getShop().getId());
        productResponse.setCategoryId(product.getCategory() == null ? null : product.getCategory().getId());
        return productResponse;
    }

    public List<ProductResponse> toResponseList(List<Product> products) {
        return products.stream().map(this::toResponse).toList();
    }

    public ProductCardResponse toCardResponse(Product product) {
        ProductCardResponse response = new ProductCardResponse();
        response.setId(product.getId());
        response.setProductName(product.getProductName());
        response.setPrimaryImageUrl(getPrimaryImageUrl(product));
        response.setProductStatus(product.getProductStatus());
        return response;
    }

    public ProductDetailResponse toDetailResponse(Product product) {
        ProductDetailResponse response = new ProductDetailResponse();
        response.setId(product.getId());
        response.setProductName(product.getProductName());
        response.setDescription(product.getDescription());
        response.setImageUrls(copyImageUrls(product));
        response.setPrimaryImageUrl(getPrimaryImageUrl(product));
        response.setProductStatus(product.getProductStatus());
        response.setShopId(product.getShop() == null ? null : product.getShop().getId());
        response.setCategoryId(product.getCategory() == null ? null : product.getCategory().getId());
        return response;
    }

    private List<String> copyImageUrls(Product product) {
        return product.getImageUrls() == null ? List.of() : List.copyOf(product.getImageUrls());
    }

    private String getPrimaryImageUrl(Product product) {
        return product.getImageUrls() == null || product.getImageUrls().isEmpty()
                ? null
                : product.getImageUrls().getFirst();
    }
}
