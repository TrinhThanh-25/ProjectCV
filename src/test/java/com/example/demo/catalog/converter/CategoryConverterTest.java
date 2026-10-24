package com.example.demo.catalog.converter;

import static com.example.demo.testdata.media.ImageUploadTestData.image;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.catalog.dto.response.CategoryResponse;
import com.example.demo.catalog.entity.Category;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CategoryConverterTest {

    private final CategoryConverter converter = new CategoryConverter();

    @ParameterizedTest(name = "hasParent={0}")
    @ValueSource(booleans = { true, false })
    void toResponse_shouldMapAllFieldsWithOptionalParent(boolean hasParent) {
        Category root = category(1L, "Root", 20L);
        Category child = category(2L, "Child", 21L);
        child.setParent(hasParent ? root : null);

        CategoryResponse result = converter.toResponse(child);

        assertThat(result)
            .extracting("id", "categoryName", "imageId", "parentId")
            .containsExactly(
                2L, "Child", 21L, hasParent ? 1L : null
            );
    }

    private Category category(Long id, String name, Long imageId) {
        Category category = new Category();
        category.setId(id);
        category.setCategoryName(name);
        category.setImage(image(imageId));
        return category;
    }
}
