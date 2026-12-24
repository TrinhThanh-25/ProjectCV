# Checkout's service read `OrderProperties` from `config`, and its response used an entity enum

- **Date/time found:** 2026-12-24 15:50 (+07:00)
- **Date/time resolved:** 2026-12-24 15:54 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** order / COD checkout
- **Related issue / spec:** `.scratch/order-lifecycle/issues/01-cod-checkout.md`
- **Related commits:**
  - Introduced by: never committed (caught before `3e3a342`)
  - Fixed by: `3e3a342` feat(order): check out the selected Cart items with cash on delivery
- **Related branch / PR:** `docs/order-lifecycle`

## What occurred
The first full `./mvnw verify` of ticket 01 failed in `ArchitectureRulesTest.modulePackagesFollowTheLayeredStructure` with 5 violations. The new checkout ITs had passed when run on their own, so only the full gate showed it.

```text
Rule 'Module internals follow the layer table in architecture.md#module-structure' was violated (5 times):
Constructor <...order.internal.service.CheckoutService.<init>(..., ...order.internal.config.properties.OrderProperties, java.time.Clock)> calls method <...OrderProperties.shippingFee()> in (CheckoutService.java:72)
Constructor <...CheckoutService.<init>(...)> has parameter of type <...OrderProperties> in (CheckoutService.java:0)
Field <...order.internal.web.buyer.response.CheckoutResponse$OrderResponse.status> has type <...order.internal.entity.enums.OrderStatus> in (CheckoutResponse.java:0)
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw verify` → `ArchitectureRulesTest.modulePackagesFollowTheLayeredStructure`, `Tests run: 294, Failures: 1`, `BUILD FAILURE`
- **Stack trace:** see above
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
[ERROR] Tests run: 30, Failures: 1, Errors: 0, Skipped: 0 <<< FAILURE! -- in com.trinhthanh.marketplace.architecture.ArchitectureRulesTest
```

## Root cause
Trigger: `CheckoutService` took `OrderProperties` (in `internal.config`) to read the shipping fee, and `CheckoutView`/`CheckoutResponse` carried `OrderStatus` (in `internal.entity.enums`). Underlying cause: architecture.md's layer table lets `service` depend only on `entity`, `repository`, `integration` and other modules' public API, and `web` only on `service`. The code was written without checking that table, the same slip as entries 0015 and 0018.

## Risks it brings
None at runtime: the build gate stopped it. Left in, `config` would become a dependency of the domain layer and the web DTOs would be coupled to the persistence enum.

## How we solved it
- `OrderConfiguration` now builds a `ShippingFee` record (in `internal.service`) from `OrderProperties`, and `CheckoutService` takes that, as `VerificationConfiguration` builds `VerificationCodes`.
- `CheckoutView.OrderView.status` and `CheckoutResponse.OrderResponse.status` are the status name as a `String`, as `ShopView` does for `ShopStatus`.
- Rejected: moving `OrderStatus` out of `entity.enums` (the table puts the enums an entity maps there).

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/order/internal/service/CheckoutService.java
            OrderProperties properties,
            Clock clock) {
        ...
        this.shippingFee = new Money(properties.shippingFee(), Money.VND);
```

## Code after
```java
// file: src/main/java/com/trinhthanh/marketplace/order/internal/service/CheckoutService.java
            ShippingFee shippingFee,
            Clock clock) {
        ...
        this.shippingFee = shippingFee.perOrder();

// file: src/main/java/com/trinhthanh/marketplace/order/internal/config/OrderConfiguration.java
    @Bean
    ShippingFee shippingFee(OrderProperties properties) {
        return new ShippingFee(new Money(properties.shippingFee(), Money.VND));
    }
```

## Prevention / lessons
Before a service takes configuration, route it through a value bean built in `config`; before a response carries an enum, check where the enum lives. Run `./mvnw test` (which includes `ArchitectureRulesTest`) before the ITs, not only the new IT classes.

## Verification
`./mvnw verify` after the fix (see the ticket 01 commit).
