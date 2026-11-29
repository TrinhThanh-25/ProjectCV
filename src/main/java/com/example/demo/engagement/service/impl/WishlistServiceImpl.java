package com.example.demo.engagement.service.impl;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.converter.PageConverter;
import com.example.demo.common.response.PageResponse;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.engagement.repository.WishlistRepository;
import com.example.demo.engagement.service.WishlistService;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WishlistServiceImpl implements WishlistService {

    private final WishlistRepository wishlistRepository;
    private final UserService userService;
    private final ProductService productService;

    public WishlistServiceImpl(
        WishlistRepository wishlistRepository,
        UserService userService,
        ProductService productService
    ) {
        this.wishlistRepository = wishlistRepository;
        this.userService = userService;
        this.productService = productService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductCardResponse> getWishlist(Long userId, Pageable pageable) {
        userService.getUserEntity(userId);
        Page<Wishlist> wishlist = wishlistRepository.findByUserId(userId, pageable);
        List<Product> products = wishlist.getContent().stream()
            .map(Wishlist::getProduct)
            .toList();
        return PageConverter.toResponse(wishlist, productService.getProductCards(products));
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.example.demo.catalog.repository.query.ProductQueryRepository productQueries;

    @org.springframework.beans.factory.annotation.Autowired private com.example.demo.catalog.repository.ProductRepository products;
    @org.springframework.beans.factory.annotation.Autowired private com.example.demo.catalog.repository.ProductVariantRepository variants;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<com.example.demo.engagement.dto.response.WishlistProductResponse>
            getWishlist(
                    Long userId,
                    Pageable pageable,
                    com.example.demo.catalog.dto.request.ProductFilter filter) {
        userService.getUserEntity(userId);
        var page=productQueries.page(filter,pageable,null,userId);
        var ids=page.stream().map(com.example.demo.catalog.repository.query.ProductQueryRepository.Row::productId).toList();
        if(ids.isEmpty())return PageConverter.toResponse(page,List.of());
        var byId =
                products.findByIdIn(ids).stream()
                        .collect(
                                java.util.stream.Collectors.toMap(
                                        com.example.demo.catalog.entity.Product::getId, p -> p));
        var ordered=ids.stream().map(byId::get).toList();
        var cards=productService.getProductCards(ordered);
        var stock=variants.findByProductIdIn(ids).stream().collect(java.util.stream.Collectors.groupingBy(v->v.getProduct().getId()));
        var result=new java.util.ArrayList<com.example.demo.engagement.dto.response.WishlistProductResponse>();
        for(var c:cards){var p=byId.get(c.getId());var reasons=new java.util.ArrayList<String>();
            if (p.getProductStatus() != com.example.demo.catalog.enums.ProductStatus.ACTIVE)
                reasons.add("PRODUCT_INACTIVE");
            if (p.getShop().getShopStatus() != com.example.demo.shop.enums.ShopStatus.ACTIVE)
                reasons.add("SHOP_INACTIVE");
            var vs=stock.getOrDefault(p.getId(),List.of());
            if (vs.stream()
                    .noneMatch(
                            v ->
                                    com.example.demo.catalog.util.ProductVariantUtils
                                                    .getAvailableStock(v)
                                            > 0)) reasons.add("OUT_OF_STOCK");
            if (vs.stream()
                    .noneMatch(
                            v ->
                                    com.example.demo.catalog.util.ProductVariantUtils.isValidPrice(
                                            v.getSellingPrice()))) reasons.add("NO_VALID_PRICE");
            boolean purchasable=vs.stream().anyMatch(com.example.demo.catalog.util.ProductVariantUtils::isPurchasable);
            result.add(
                    com.example.demo.engagement.dto.response.WishlistProductResponse.builder()
                            .id(c.getId())
                            .productName(c.getProductName())
                            .primaryImageId(c.getPrimaryImageId())
                            .minPrice(reasons.contains("NO_VALID_PRICE") ? null : c.getMinPrice())
                            .maxPrice(reasons.contains("NO_VALID_PRICE") ? null : c.getMaxPrice())
                            .soldCount(c.getSoldCount())
                            .productStatus(c.getProductStatus())
                            .rating(c.getRating())
                            .purchasable(purchasable)
                            .unavailabilityReasons(reasons)
                            .build());
        }
        return PageConverter.toResponse(page,result);
    }

    @Override
    @Transactional
    public ProductCardResponse addProduct(Long userId, Long productId) {
        // Serialize membership mutations for the same user, including absent rows.
        User user = userService.getUserEntityForUpdate(userId);
        Wishlist existing = wishlistRepository.findByUserIdAndProductId(userId, productId).orElse(null);
        if (existing != null) {
            return productService.getProductCard(existing.getProduct());
        }
        Product product = productService.getProductEntity(productId);
        Wishlist wishlist = new Wishlist();
        wishlist.setUser(user);
        wishlist.setProduct(product);
        wishlist.setAddedAt(Instant.now());
        wishlist = wishlistRepository.save(wishlist);
        return productService.getProductCard(wishlist.getProduct());
    }

    @Override
    @Transactional
    public void removeProduct(Long userId, Long productId) {
        userService.getUserEntityForUpdate(userId);
        wishlistRepository.findByUserIdAndProductId(userId, productId)
            .ifPresent(wishlistRepository::delete);
    }
}
