package com.example.demo.cart.entity;

import java.util.List;

import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.user.entity.User;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "carts")
@Getter
@Setter
public class Cart {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    @NotNull
    private User user;

    @OneToMany(mappedBy = "cart")
    private List<CartItem> cartItems;

    @ManyToOne(optional = true)
    @JoinColumn(name = "platform_voucher_id", nullable = true)
    private PlatformVoucher platformVoucher;

    @OneToMany(mappedBy = "cart")
    private List<CartShopVoucher> shopVouchers;
}
