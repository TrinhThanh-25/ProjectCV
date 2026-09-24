package com.example.demo.catalog.converter;

import com.example.demo.catalog.dto.request.ProductRequest;
import com.example.demo.catalog.dto.response.ProductResponse;
import com.example.demo.catalog.entity.Product;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ProductConverter {

    public Product toEntity(ProductRequest productRequest) {
        Product product = new Product();
        product.setProductName(productRequest.getProductName());
        product.setDescription(productRequest.getDescription());
        product.setProductStatus(productRequest.getProductStatus());
        return product;
    }

    public ProductResponse toResponse(Product product) {
        ProductResponse productResponse = new ProductResponse();
        productResponse.setId(product.getId());
        productResponse.setProductName(product.getProductName());
        productResponse.setDescription(product.getDescription());
        productResponse.setProductStatus(product.getProductStatus());
        productResponse.setShopId(product.getShop() == null ? null : product.getShop().getId());
        productResponse.setCategoryId(product.getCategory() == null ? null : product.getCategory().getId());
        return productResponse;
    }

    public List<ProductResponse> toResponseList(List<Product> products) {
        return products.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            ProductRequest productRequest,
            Product product
    ) {
        product.setProductName(productRequest.getProductName());
        product.setDescription(productRequest.getDescription());
        product.setProductStatus(productRequest.getProductStatus());
    }
}
