package com.example.demo;

import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.boot.spi.MetadataImplementor;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.dialect.PostgreSQLDialect;
import org.junit.jupiter.api.Test;

class EntityMappingTests {
    private static final String[] ENTITY_NAMES = {
            "cart.entity.Cart",
            "cart.entity.CartItem",
            "catalog.entity.Category",
            "catalog.entity.Inventory",
            "catalog.entity.Product",
            "catalog.entity.ProductImage",
            "catalog.entity.ProductVariant",
            "engagement.entity.Review",
            "engagement.entity.UserShopFollow",
            "engagement.entity.Wishlist",
            "media.entity.MediaAsset",
            "order.entity.Checkout",
            "order.entity.Order",
            "order.entity.OrderItem",
            "payment.entity.Payment",
            "payment.entity.Refund",
            "promotion.entity.PlatformVoucher",
            "promotion.entity.PlatformVoucherRedemption",
            "promotion.entity.ShopVoucher",
            "promotion.entity.ShopVoucherRedemption",
            "promotion.entity.UserPlatformVoucher",
            "returnrequest.entity.ReturnItem",
            "returnrequest.entity.ReturnRequest",
            "shipping.entity.Carrier",
            "shipping.entity.Shipment",
            "shipping.entity.ShipmentItem",
            "shipping.entity.ShipmentTrackingEvent",
            "shop.entity.Shop",
            "user.entity.Address",
            "user.entity.Role",
            "user.entity.User"
    };

    public static void main(String[] args) throws ClassNotFoundException {
        new EntityMappingTests().allProductionEntityMappingsAreValid();
        System.out.println("Production JPA mappings validated.");
    }

    @Test
    void allProductionEntityMappingsAreValid() throws ClassNotFoundException {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting(AvailableSettings.DIALECT, PostgreSQLDialect.class)
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .build();
        try {
            MetadataSources sources = new MetadataSources(registry);
            for (String entityName : ENTITY_NAMES) {
                sources.addAnnotatedClass(Class.forName("com.example.demo." + entityName));
            }
            ((MetadataImplementor) sources.buildMetadata()).validate();
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}
