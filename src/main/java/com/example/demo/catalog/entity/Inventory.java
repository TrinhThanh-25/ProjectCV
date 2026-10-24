package com.example.demo.catalog.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "inventories")
@Getter
@Setter
public class Inventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Column(name = "on_hand_quantity")
    @NotNull
    @PositiveOrZero
    private Integer onHandQuantity;

    @Column(name = "reserved_quantity")
    @NotNull
    @PositiveOrZero
    private Integer reservedQuantity;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "product_variant_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @NotNull
    private ProductVariant productVariant;

    public int getAvailableQuantity() {
        if (onHandQuantity == null) {
            return 0;
        }
        int reserved = reservedQuantity == null ? 0 : reservedQuantity;
        return Math.max(onHandQuantity - reserved, 0);
    }

    @JsonIgnore
    @AssertTrue(message = "Reserved quantity cannot exceed on-hand quantity")
    public boolean isReservedQuantityValid() {
        return (
            onHandQuantity == null || reservedQuantity == null || reservedQuantity <= onHandQuantity
        );
    }
}
