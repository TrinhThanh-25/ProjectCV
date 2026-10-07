package com.example.demo.shipping.entity;

import lombok.Getter;
import lombok.Setter;

import com.example.demo.order.entity.OrderItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "shipment_items", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"shipment_id", "order_item_id"})
})
@Getter
@Setter
public class ShipmentItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quantity")
    private Integer quantity;

    @ManyToOne(optional = false)
    @JoinColumn(name = "shipment_id", nullable = false)
    @NotNull
    private Shipment shipment;

    @ManyToOne(optional = false)
    @JoinColumn(name = "order_item_id", nullable = false)
    @NotNull
    private OrderItem orderItem;
}
