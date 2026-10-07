package com.example.demo.order.entity;

import lombok.Getter;
import lombok.Setter;

import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import com.example.demo.order.enums.CheckoutStatus;
import com.example.demo.order.enums.CurrencyCode;
import com.example.demo.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "checkouts")
@Getter
@Setter
public class Checkout {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "placed_at")
    private LocalDateTime placedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "currency")
    private CurrencyCode currency;

    @Column(name = "payable_total")
    private BigDecimal payableTotal;

    @Enumerated(EnumType.STRING)
    @Column(name = "checkout_status")
    private CheckoutStatus checkoutStatus;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @NotNull
    private User user;

    @OneToMany(mappedBy = "checkout")
    @NotEmpty
    private List<Order> orders;

    @OneToOne(mappedBy = "checkout")
    private PlatformVoucherRedemption platformVoucherRedemption;
}
