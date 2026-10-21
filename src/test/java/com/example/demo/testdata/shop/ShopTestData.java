package com.example.demo.testdata.shop;

import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.user.UserTestData.activeUser;
import static com.example.demo.testdata.user.UserTestData.user;

import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;

public final class ShopTestData {

    private ShopTestData() {}

    public static Shop shop() {
        Shop shop = new Shop();
        shop.setId(2L);
        shop.setShopName("Demo shop");
        shop.setShopStatus(ShopStatus.ACTIVE);
        shop.setOwner(user());
        return shop;
    }

    public static Shop activeShop() {
        Shop shop = shop();
        shop.setOwner(activeUser());
        shop.setAddress("123 Main Street");
        shop.setJoinDate(EVENT_TIME);
        return shop;
    }

    public static Shop pendingShop() {
        Shop shop = activeShop();
        shop.setShopStatus(ShopStatus.PENDING);
        return shop;
    }

    public static Shop suspendedShop() {
        Shop shop = activeShop();
        shop.setShopStatus(ShopStatus.SUSPENDED);
        return shop;
    }

    public static Shop closedShop() {
        Shop shop = activeShop();
        shop.setShopStatus(ShopStatus.CLOSED);
        return shop;
    }
}
