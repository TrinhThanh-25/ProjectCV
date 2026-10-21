package com.example.demo.fixture.catalog;

import static com.example.demo.testdata.common.UniqueTestData.unique;

import com.example.demo.catalog.entity.Category;
import com.example.demo.catalog.entity.Inventory;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.fixture.shop.ShopFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.shop.entity.Shop;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.transaction.PlatformTransactionManager;

public final class ProductFixtures extends JpaFixtureSupport {

    public ProductFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public record Catalog(Long ownerId, Long shopId, Long productId, Long variantId) {}

    public Catalog catalog() {
        Long owner = new UserFixtures(entityManager, transactionManager).user();
        Long shop = new ShopFixtures(entityManager, transactionManager).shop(owner);
        return persistFixture(() -> {
            Category category = new Category();
            category.setCategoryName("Test category");
            entityManager.persist(category);
            Product product = new Product();
            product.setProductName("Test product");
            product.setProductStatus(ProductStatus.ACTIVE);
            product.setCategory(category);
            product.setShop(entityManager.getReference(Shop.class, shop));
            product.setImageUrls(
                new ArrayList<>(
                    List.of("https://example.test/first.png", "https://example.test/second.png")
                )
            );
            ProductVariant variant = new ProductVariant();
            variant.setProduct(product);
            variant.setSku(unique("sku_"));
            variant.setOptionCombination("Blue / M");
            variant.setSellingPrice(new BigDecimal("100"));
            variant.setImageUrl("https://example.test/variant.png");
            Inventory inventory = new Inventory();
            inventory.setProductVariant(variant);
            inventory.setOnHandQuantity(10);
            inventory.setReservedQuantity(2);
            variant.setInventory(inventory);
            product.setVariants(new ArrayList<>(List.of(variant)));
            entityManager.persist(product);
            entityManager.persist(variant);
            entityManager.persist(inventory);
            return new Catalog(owner, shop, product.getId(), variant.getId());
        });
    }
}
