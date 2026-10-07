package com.example.demo.promotion.entity;

import lombok.Getter;
import lombok.Setter;

import com.example.demo.user.entity.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "user_platform_vouchers", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"user_id", "platform_voucher_id"})
})
@Getter
@Setter
public class UserPlatformVoucher {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quantity")
    private Integer quantity;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @NotNull
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "platform_voucher_id", nullable = false)
    @NotNull
    private PlatformVoucher platformVoucher;
}
