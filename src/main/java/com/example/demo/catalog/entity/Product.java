package com.example.demo.catalog.entity;

import lombok.Getter;
import lombok.Setter;

import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.shop.entity.Shop;
import jakarta.persistence.Column;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@Entity
@Table(name = "products")
@Getter
@Setter
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_name")
    private String productName;

    @Column(name = "description")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_status")
    private ProductStatus productStatus;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "product_images",
            joinColumns = @JoinColumn(name = "product_id")
    )
    @OrderColumn(name = "display_order")
    @Column(name = "image_url", length = 2048, nullable = false)
    private List<String> imageUrls;

    @ManyToOne(optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    @NotNull
    private Shop shop;

    @ManyToOne(optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    @NotNull
    private Category category;

    @OneToMany(mappedBy = "product")
    @NotEmpty
    private List<ProductVariant> variants;

    @OneToMany(mappedBy = "product")
    private List<Wishlist> wishlistItems;

}
