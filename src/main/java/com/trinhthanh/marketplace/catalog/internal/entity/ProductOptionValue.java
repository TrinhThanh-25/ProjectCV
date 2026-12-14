package com.trinhthanh.marketplace.catalog.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

/** One value of an Option, such as Red. */
@Entity
@Table(name = "product_option_values")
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
