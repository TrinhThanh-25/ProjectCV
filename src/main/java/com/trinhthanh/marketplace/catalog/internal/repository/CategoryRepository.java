package com.trinhthanh.marketplace.catalog.internal.repository;

import com.trinhthanh.marketplace.catalog.internal.entity.Category;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Categories. The tree is small, so it is read whole in one query. */
public interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findAllByOrderByPositionAsc();

    boolean existsByParentId(UUID parentId);
}
