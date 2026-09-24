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
import java.math.BigDecimal;
import java.util.List;

@Entity
@Table(name = "product_variants")
@Getter
@Setter
public class ProductVariant {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sku")
    private String sku;

    @Column(name = "option_combination")
    private String optionCombination;

    @Column(name = "selling_price")
    private BigDecimal sellingPrice;

    @Column(name = "weight")
    private BigDecimal weight;

    @ManyToOne
    @JoinColumn(name = "product_id")
    private Product product;

    @OneToOne(mappedBy = "productVariant")
    private Inventory inventory;

    @OneToMany(mappedBy = "productVariant")
    private List<CartItem> cartItems;

    @OneToMany(mappedBy = "productVariant")
    private List<OrderItem> orderItems;
}
