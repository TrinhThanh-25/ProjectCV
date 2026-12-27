package com.trinhthanh.marketplace.inventory.internal.entity;

import com.trinhthanh.marketplace.inventory.internal.entity.enums.ReservationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Stock held for one Order (CONTEXT.md: Reservation). {@code orderId} is a plain ID: {@code inventory} cannot see
 * {@code order}. Never deleted: a released or committed Reservation keeps its row with its status.
 */
@Entity
@Table(name = "reservations")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Reservation {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReservationStatus status;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    private Reservation(UUID orderId, UUID variantId, int quantity) {
        this.orderId = orderId;
        this.variantId = variantId;
        this.quantity = quantity;
        this.status = ReservationStatus.ACTIVE;
    }

    public static Reservation active(UUID orderId, UUID variantId, int quantity) {
        return new Reservation(orderId, variantId, quantity);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Reservation that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Reservation.class.hashCode();
    }
}
