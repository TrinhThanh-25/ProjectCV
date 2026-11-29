package com.example.demo.idempotency.application;

public enum ProtectedOperation {
    CHECKOUT("cart.checkout.v1", "CART_MANAGE"),
    PAY("orders.pay.v1", "ORDER_MANAGE", "PAYMENT_MANAGE"),
    CREATE_ADDRESS("addresses.create.v1", "ADDRESS_MANAGE"),
    CREATE_REVIEW("reviews.create.v1", "REVIEW_MANAGE"),
    CHANGE_PASSWORD("auth.change-password.v1"),
    CHANGE_VARIANT("cart.item.change-variant.v1", "CART_MANAGE");

    private final String id;
    private final String[] permissions;

    ProtectedOperation(String id, String... permissions) {
        this.id = id;
        this.permissions = permissions;
    }

    public String id() { return id; }
    public String[] permissions() { return permissions.clone(); }
}
