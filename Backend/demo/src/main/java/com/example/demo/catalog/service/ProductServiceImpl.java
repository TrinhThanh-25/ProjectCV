package com.example.demo.catalog.service;

import com.example.demo.catalog.converter.CategoryConverter;
import com.example.demo.catalog.converter.ProductConverter;
import com.example.demo.catalog.converter.ProductImageConverter;
import com.example.demo.catalog.converter.ProductVariantConverter;
import com.example.demo.catalog.dto.response.CategoryResponse;
import com.example.demo.catalog.dto.request.ProductRequest;
import com.example.demo.catalog.dto.response.ProductImageResponse;
import com.example.demo.catalog.dto.response.ProductResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.repository.ProductRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import com.example.demo.catalog.repository.CategoryRepository;
import com.example.demo.catalog.repository.ProductImageRepository;
import com.example.demo.catalog.repository.ProductVariantRepository;
import com.example.demo.catalog.entity.Category;
import com.example.demo.catalog.entity.ProductImage;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.repository.ShopRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductVariantRepository productVariantRepository;
    private final ProductImageRepository productImageRepository;
    private final UserRepository userRepository;
    private final ShopRepository shopRepository;
    private final ProductConverter productConverter;
    private final CategoryConverter categoryConverter;
    private final ProductVariantConverter productVariantConverter;
    private final ProductImageConverter productImageConverter;

    public ProductServiceImpl(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            ProductVariantRepository productVariantRepository,
            ProductImageRepository productImageRepository,
            UserRepository userRepository,
            ShopRepository shopRepository,
            ProductConverter productConverter,
            CategoryConverter categoryConverter,
            ProductVariantConverter productVariantConverter,
            ProductImageConverter productImageConverter) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.productVariantRepository = productVariantRepository;
        this.productImageRepository = productImageRepository;
        this.userRepository = userRepository;
        this.shopRepository = shopRepository;
        this.productConverter = productConverter;
        this.categoryConverter = categoryConverter;
        this.productVariantConverter = productVariantConverter;
        this.productImageConverter = productImageConverter;
    }

    @Override
    public List<ProductResponse> getAllProducts() {
        List<Product> products = productRepository.findAll();
        return productConverter.toResponseList(products);
    }

    @Override
    public ProductResponse getProductById(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        return productConverter.toResponse(product);
    }

    @Override
    public CategoryResponse getProductCategory(Long productId) {
        getProduct(productId);
        Category category = categoryRepository.findByProductsId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        return categoryConverter.toResponse(category);
    }

    @Override
    public List<ProductVariantResponse> getProductVariants(Long productId) {
        getProduct(productId);
        List<ProductVariant> variants = productVariantRepository.findByProductId(productId);
        return productVariantConverter.toResponseList(variants);
    }

    @Override
    public List<ProductImageResponse> getProductImages(Long productId) {
        getProduct(productId);
        List<ProductImage> images = productImageRepository.findByProductId(productId);
        return productImageConverter.toResponseList(images);
    }

    @Override
    public List<ProductResponse> getProductsByShopId(Long shopId) {
        shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
        List<Product> products = productRepository.findByShopId(shopId);
        return productConverter.toResponseList(products);
    }

    @Override
    @Transactional
    public ProductResponse createProduct(Long userId, ProductRequest productRequest) {
        getUser(userId);
        Shop shop = getShopByOwnerId(userId);
        Product product = productConverter.toEntity(productRequest);
        product.setShop(shop);
        product = productRepository.save(product);
        return productConverter.toResponse(product);
    }

    @Override
    public List<ProductResponse> getProductsByOwnerId(Long userId) {
        getUser(userId);
        getShopByOwnerId(userId);
        List<Product> products = productRepository.findByShopOwnerId(userId);
        return productConverter.toResponseList(products);
    }

    @Override
    public ProductResponse getProductByOwnerIdAndId(Long userId, Long productId) {
        getUser(userId);
        Product product = productRepository.findByShopOwnerIdAndId(userId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        return productConverter.toResponse(product);
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(Long userId, Long productId, ProductRequest productRequest) {
        getUser(userId);
        Product product = productRepository.findByShopOwnerIdAndId(userId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        productConverter.updateEntity(productRequest, product);
        product = productRepository.save(product);
        return productConverter.toResponse(product);
    }

    @Override
    @Transactional
    public void deleteProduct(Long userId, Long productId) {
        getUser(userId);
        Product product = productRepository.findByShopOwnerIdAndId(userId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        productRepository.delete(product);
    }

    private Product getProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Shop getShopByOwnerId(Long userId) {
        return shopRepository.findByOwnerId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
    }
}
