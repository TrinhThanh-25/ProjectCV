package com.example.demo.catalog.entity;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(name = "inventories")
@Getter
@Setter
public class Inventory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "on_hand_quantity")
    private Integer onHandQuantity;

    @Column(name = "reserved_quantity")
    private Integer reservedQuantity;

    @OneToOne(optional = false)
    @JoinColumn(name = "product_variant_id", nullable = false, unique = true)
    @NotNull
    private ProductVariant productVariant;
}
