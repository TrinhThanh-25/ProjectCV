package com.example.demo.catalog.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.example.demo.catalog.dto.response.CategoryResponse;
import com.example.demo.catalog.entity.Category;
import java.util.List;
import org.junit.jupiter.api.Test;

class CategoryConverterTest {

    private final CategoryConverter converter = new CategoryConverter();

    @Test
    void toResponseList_shouldMapAllFieldsInInputOrder() {
        Category root = category(1L, "Root", "root-image");
        Category child = category(2L, "Child", "child-image");
        child.setParent(root);

        List<CategoryResponse> result = converter.toResponseList(List.of(child, root));

        assertThat(result)
            .extracting("id", "categoryName", "imageUrl", "parentId")
            .containsExactly(
                tuple(2L, "Child", "child-image", 1L),
                tuple(1L, "Root", "root-image", null)
            );
    }

    @Test
    void toResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toResponseList(List.of())).isEmpty();
    }

    private Category category(Long id, String name, String image) {
        Category category = new Category();
        category.setId(id);
        category.setCategoryName(name);
        category.setImageUrl(image);
        return category;
    }
}
