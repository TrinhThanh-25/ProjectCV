package com.example.demo.testdata.catalog;

import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.shop.ShopTestData.activeShop;
import static com.example.demo.testdata.shop.ShopTestData.closedShop;
import static com.example.demo.testdata.shop.ShopTestData.shop;

import com.example.demo.catalog.entity.Category;
import com.example.demo.catalog.entity.Inventory;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import java.math.BigDecimal;
import java.util.ArrayList;

public final class ProductTestData {

    private ProductTestData() {}

    public static Product product() {
        Product product = new Product();
        product.setId(3L);
        product.setProductName("Demo product");
        product.setProductStatus(ProductStatus.ACTIVE);
        product.setShop(shop());
        return product;
    }

    public static ProductVariant variant() {
        ProductVariant variant = new ProductVariant();
        variant.setId(4L);
        variant.setProduct(product());
        variant.setSellingPrice(money("100.00"));
        variant.setOptionCombination("Blue / M");
        variant.setImageUrl("https://example.com/item.png");
        Inventory inventory = new Inventory();
        inventory.setOnHandQuantity(10);
        inventory.setReservedQuantity(2);
        variant.setInventory(inventory);
        return variant;
    }

    public static Product activeProduct() {
        Product product = product();
        product.setShop(activeShop());
        product.setCategory(category());
        product.setImageUrls(new ArrayList<>());
        product.setVariants(new ArrayList<>());
        return product;
    }

    public static Product inactiveProduct() {
        Product product = activeProduct();
        product.setProductStatus(ProductStatus.INACTIVE);
        return product;
    }

    public static Product draftProduct() {
        Product product = activeProduct();
        product.setProductStatus(ProductStatus.DRAFT);
        return product;
    }

    public static Product deletedProduct() {
        Product product = activeProduct();
        product.setProductStatus(ProductStatus.DELETED);
        return product;
    }

    public static ProductVariant inStockVariant() {
        ProductVariant variant = variant();
        variant.setProduct(activeProduct());
        variant.setSku("DEMO-BLUE-M");
        variant.getInventory().setProductVariant(variant);
        variant.getProduct().getVariants().add(variant);
        return variant;
    }

    public static ProductVariant outOfStockVariant() {
        ProductVariant variant = inStockVariant();
        variant.getInventory().setOnHandQuantity(0);
        variant.getInventory().setReservedQuantity(0);
        return variant;
    }

    public static ProductVariant fullyReservedVariant() {
        ProductVariant variant = inStockVariant();
        variant.getInventory().setReservedQuantity(variant.getInventory().getOnHandQuantity());
        return variant;
    }

    public static ProductVariant inactiveProductVariant() {
        ProductVariant variant = inStockVariant();
        variant.getProduct().setProductStatus(ProductStatus.INACTIVE);
        return variant;
    }

    public static ProductVariant closedShopVariant() {
        ProductVariant variant = inStockVariant();
        variant.getProduct().setShop(closedShop());
        return variant;
    }

    public static ProductVariant freeVariant() {
        ProductVariant variant = inStockVariant();
        variant.setSellingPrice(BigDecimal.ZERO);
        return variant;
    }

    public static Category category() {
        Category category = new Category();
        category.setId(6L);
        category.setCategoryName("Demo category");
        return category;
    }

    public static Category childCategory() {
        Category category = category();
        category.setId(7L);
        category.setCategoryName("Child category");
        category.setParent(category());
        return category;
    }
}
