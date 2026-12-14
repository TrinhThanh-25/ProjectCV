package com.trinhthanh.marketplace.catalog.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/** A node of the platform's Category tree (CONTEXT.md: Category). Reference data from a migration, never written. */
@Entity
@Table(name = "categories")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Category {

    @Id
    private UUID id;

    @Column(name = "parent_id", updatable = false)
    private @Nullable UUID parentId;

    @Column(nullable = false, updatable = false)
    private String name;

    @Column(nullable = false, updatable = false)
    private int position;

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Category that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Category.class.hashCode();
    }
}
