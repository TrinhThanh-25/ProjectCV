package com.example.demo.catalog.entity;

import lombok.Getter;
import lombok.Setter;

import com.example.demo.cart.entity.CartItem;
import com.example.demo.order.entity.OrderItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.util.List;

@Entity
@Table(name = "product_variants", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"product_id", "option_combination"})
})
@Getter
@Setter
public class ProductVariant {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sku", unique = true)
    private String sku;

    @Column(name = "option_combination")
    private String optionCombination;

    @Column(name = "selling_price")
    private BigDecimal sellingPrice;

    @Column(name = "weight")
    private BigDecimal weight;

    @Column(name = "image_url", length = 2048)
    private String imageUrl;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    @NotNull
    private Product product;

    @OneToOne(mappedBy = "productVariant")
    @NotNull
    private Inventory inventory;

    @OneToMany(mappedBy = "productVariant")
    private List<CartItem> cartItems;

    @OneToMany(mappedBy = "productVariant")
    private List<OrderItem> orderItems;
}
