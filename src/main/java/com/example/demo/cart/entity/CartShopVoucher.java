package com.example.demo.cart.entity;

import com.example.demo.promotion.entity.ShopVoucher;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "cart_shop_vouchers", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"cart_id", "shop_voucher_id"})
})
@Getter
@Setter
public class CartShopVoucher {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    @NotNull
    private Cart cart;

    @ManyToOne(optional = false)
    @JoinColumn(name = "shop_voucher_id", nullable = false)
    @NotNull
    private ShopVoucher shopVoucher;
}
