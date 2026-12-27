package com.trinhthanh.marketplace.catalog.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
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

/** One value of an Option, such as Red: a child of its Option. */
@Entity
@Table(name = "product_option_values")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class ProductOptionValue {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "value", nullable = false)
    private String value;

    @Column(nullable = false)
    private int position;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    ProductOptionValue(String value, int position) {
        this.value = value;
        this.position = position;
    }

    void edit(String value, int position) {
        this.value = value;
        this.position = position;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof ProductOptionValue that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return ProductOptionValue.class.hashCode();
    }
}
