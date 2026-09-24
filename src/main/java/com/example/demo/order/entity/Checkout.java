package com.example.demo.order.entity;

import lombok.Getter;
import lombok.Setter;

import com.example.demo.payment.entity.Payment;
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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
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

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    @OneToMany(mappedBy = "checkout")
    private List<Order> orders;

    @OneToMany(mappedBy = "checkout")
    private List<Payment> payments;

    @OneToMany(mappedBy = "checkout")
    private List<PlatformVoucherRedemption> platformVoucherRedemptions;
}
