import hashlib
import json
import math
import random
from datetime import timedelta
from decimal import Decimal

from collector.benchmark.catalog import CatalogIndex
from collector.benchmark.store import BenchmarkStore
from collector.storage.lock import DatasetLock
from collector.util.errors import CollectorPaused
from collector.util.events import Events


ITEM_WEIGHTS = (0, 1, 1, 2, 3, 4, 5, 8)
EDGE_WEIGHTS = (0, 0, 0, 1, 2, 3, 4, 5, 10, 25)
ORDER_STATUSES = ("COMPLETED", "DELIVERED", "SHIPPED", "PROCESSING", "CONFIRMED", "PENDING")


def quota(index, count, total, weights, minimum=0):
    """Exact target count with a long tail, no million-row allocation list."""
    extra = total - minimum * count
    def prefix(n):
        blocks, tail = divmod(n, len(weights))
        return blocks * sum(weights) + sum(weights[:tail])
    denominator = prefix(count)
    if denominator == 0:
        return minimum + extra // count + int(index <= extra % count)
    return minimum + extra * prefix(index) // denominator - extra * prefix(index - 1) // denominator


def stamp(value):
    return value.isoformat(timespec="seconds")


def money(value):
    return format(Decimal(value).quantize(Decimal("0.01")), "f")


def popularity(rng, count):
    return min(count, int(rng.random() ** 3 * count) + 1) if rng.random() < 0.65 else rng.randint(1, count)


class PrivateGenerator:
    def __init__(self, settings):
        self.settings = settings
        self.store = BenchmarkStore(settings)
        self.catalog = CatalogIndex(self.store)
        self.events = Events(self.store.root)

    def rng(self, phase, identity):
        digest = hashlib.blake2b(f"{self.settings.seed}:{phase}:{identity}".encode(), digest_size=8).digest()
        return random.Random(int.from_bytes(digest, "big"))

    def row(self, identity, **values):
        return {"id": identity, "dataOrigin": "SYNTHETIC", **values}

    def commit(self, phase, checkpoint, force=False):
        self.store.set_checkpoint(phase, checkpoint)
        if force or len(self.store.pending_records) >= self.settings.batch_records:
            self.store.flush()
            self.events.emit("BENCHMARK_PROGRESS", phase=phase, checkpoint=checkpoint)

    def run(self, refresh_catalog=False):
        self.catalog.prepare(refresh=refresh_catalog)
        self._manifest()
        self._requirements()
        self._bootstrap()
        self._users()
        self._owners()
        self._inventory()
        self._edges("cart_items", self.settings.carts, self.settings.cart_items)
        self._edges("wishlists", self.settings.users, self.settings.wishlists)
        self._edges("follows", self.settings.users, self.settings.follows)
        self._orders()
        self._reviews()
        self.store.flush()
        self.events.emit("PRIVATE_BENCHMARK_GENERATED", counts=self.store.counts, catalogTargetComplete=False)

    def _manifest(self):
        settings = self.settings.model_dump(mode="json")
        # Storage/flush tuning may change safely on resume; semantic settings cannot.
        semantic = {key: value for key, value in settings.items() if key not in {"batch_records", "max_disk_gb", "min_free_gb"}}
        fingerprint = hashlib.sha256(json.dumps(semantic, sort_keys=True).encode()).hexdigest()
        folder = self.store.root / "metadata"
        folder.mkdir(parents=True, exist_ok=True)
        path = folder / "benchmark.json"
        if path.is_file() and json.loads(path.read_text(encoding="utf-8"))["configFingerprint"] != fingerprint:
            raise ValueError("Benchmark config changed; use a different output_dir for a new scenario")
        if not path.is_file():
            manifest = {"configFingerprint": fingerprint, "settings": settings, "catalog": self.catalog.manifest(),
                        "privateData": "100% synthetic; no real users/addresses/reviewer photos",
                        "loginEnabled": False, "applicationDatabaseModified": False,
                        "realCatalogGenerationAllowed": False,
                        "limitations": "Frozen real catalog may be below catalog targets; private completion is not overall completion"}
            path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False), encoding="utf-8")
        else:
            manifest = json.loads(path.read_text(encoding="utf-8"))
            manifest["catalog"] = self.catalog.manifest()
            temporary = path.with_suffix(".part.json")
            temporary.write_text(json.dumps(manifest, indent=2, ensure_ascii=False), encoding="utf-8")
            temporary.replace(path)

    def _requirements(self):
        s = self.settings
        if self.catalog.counts.get("shops", 0) > s.users:
            raise CollectorPaused("BENCHMARK_MORE_SYNTHETIC_OWNERS_REQUIRED")
        denominator = sum(ITEM_WEIGHTS) * (s.orders // len(ITEM_WEIGHTS)) + sum(ITEM_WEIGHTS[:s.orders % len(ITEM_WEIGHTS)])
        max_items = 1 + math.ceil((s.order_items - s.orders) * max(ITEM_WEIGHTS) / denominator) if denominator else math.ceil(s.order_items / s.orders)
        self.eligible_shops = [tuple(row) for row in self.store.db.execute("SELECT id,count FROM catalog_shops ORDER BY count DESC,id")]
        self.shop_groups = {}
        if not self.eligible_shops or self.eligible_shops[0][1] < max_items:
            raise CollectorPaused("REAL_VARIANTS_REQUIRED: need a shop with enough distinct priced VND variants for order-item uniqueness")
        self.max_cart_items = max(quota(i, s.carts, s.cart_items, EDGE_WEIGHTS) for i in range(1, min(s.carts, len(EDGE_WEIGHTS)) + 1))
        if self.catalog.usable_variants < self.max_cart_items:
            raise CollectorPaused("REAL_VARIANTS_REQUIRED: not enough unique variants for cart quotas")
        if self.catalog.counts.get("products", 0) < math.ceil(s.wishlists / s.users):
            raise CollectorPaused("REAL_PRODUCTS_REQUIRED: wishlist capacity too small")
        if self.catalog.counts.get("shops", 0) < math.ceil(s.follows / s.users) + 1:
            raise CollectorPaused("REAL_SHOPS_REQUIRED: follow capacity too small")

    def _bootstrap(self):
        if self.store.checkpoint("bootstrap", False):
            return
        for identity, name in enumerate(("USER", "ADMIN"), 1):
            self.store.add("roles", self.row(identity, roleName=name))
        for identity in range(1, 4):
            self.store.add("carriers", self.row(identity, carrierName=f"Demo Carrier {identity}"))
        self.commit("bootstrap", True, True)

    def _users(self):
        s = self.settings
        start = self.store.checkpoint("users", 1)
        for identity in range(start, s.users + 1):
            rng = self.rng("user", identity)
            joined = s.reference_time - timedelta(days=rng.randint(900, 2000))
            self.store.add("users", self.row(identity, displayName=f"Demo User {identity:06d}", username=f"demo_{identity:06d}",
                password="!synthetic-disabled", email=f"demo_{identity:06d}@example.invalid", phoneNumber=None,
                accountStatus=rng.choices(("ACTIVE", "INACTIVE", "SUSPENDED", "BANNED"), (88, 8, 3, 1))[0],
                gender=rng.choice(("MALE", "FEMALE", "OTHER")), dateOfBirth=stamp(s.reference_time.replace(year=1980 + identity % 25, month=1 + identity % 12, day=1 + identity % 28)),
                joinedAt=stamp(joined), profileImageUrl=None))
            self.store.add("user_roles", self.row(identity, userId=identity, roleId=1), references={"userId": "users", "roleId": "roles"}, unique_pairs=[("userId", "roleId")])
            self.store.add("addresses", self.row(identity, userId=identity, recipientName=f"Demo User {identity:06d}",
                recipientPhone="0000000000", addressText=f"DEMO ADDRESS {identity:06d}, Synthetic District {identity % 100}, Test City", isDefault=True), references={"userId": "users"})
            if identity <= s.carts:
                self.store.add("carts", self.row(identity, userId=identity, platformVoucherId=None), references={"userId": "users"}, unique_pairs=[("userId", "userId")])
            self.commit("users", identity + 1)
        self.commit("users", s.users + 1, True)

    def _owners(self):
        count = self.catalog.counts.get("shops", 0)
        for identity in range(self.store.checkpoint("owners", 1), count + 1):
            self.store.add("shop_owners", self.row(identity, shopId=identity, ownerId=identity), references={"shopId": "shops", "ownerId": "users"}, unique_pairs=[("ownerId", "ownerId")])
            self.commit("owners", identity + 1)
        self.commit("owners", count + 1, True)

    def _inventory(self):
        count = self.catalog.counts.get("variants", 0)
        for identity in range(self.store.checkpoint("inventory", 1), count + 1):
            rng = self.rng("stock", identity)
            stock = 0 if rng.random() < 0.12 else int(rng.lognormvariate(4, 1.2)) + 1
            self.store.add("inventories", self.row(identity, productVariantId=identity, onHandQuantity=stock, reservedQuantity=rng.randint(0, stock)), references={"productVariantId": "variants"}, unique_pairs=[("productVariantId", "productVariantId")])
            self.commit("inventory", identity + 1)
        self.commit("inventory", count + 1, True)

    def _edges(self, kind, users, total):
        saved = self.store.checkpoint(kind, {"user": 1, "nextId": 1})
        next_id = saved["nextId"]
        capacity = {"cart_items": self.catalog.usable_variants, "wishlists": self.catalog.counts.get("products", 0), "follows": self.catalog.counts.get("shops", 0)}[kind]
        for user in range(saved["user"], users + 1):
            rng = self.rng(kind, user)
            count = quota(user, users, total, EDGE_WEIGHTS) if kind == "cart_items" else total // users + int(user <= total % users)
            chosen = set()
            for _ in range(count):
                candidate = popularity(rng, capacity)
                while candidate in chosen or kind == "follows" and candidate == user:
                    candidate = candidate % capacity + 1
                chosen.add(candidate)
                date = stamp(self.settings.reference_time - timedelta(days=rng.randint(0, 60), seconds=rng.randint(0, 86400)))
                if kind == "cart_items":
                    variant = self.catalog.global_variant(candidate)
                    row = self.row(next_id, cartId=user, productVariantId=variant["id"], quantity=rng.choices((1, 2, 3, 5, 20), (65, 20, 10, 4, 1))[0], addedAt=date, isSelected=rng.random() < 0.7)
                    refs, pairs = {"cartId": "carts", "productVariantId": "variants"}, [("cartId", "productVariantId")]
                elif kind == "wishlists":
                    row = self.row(next_id, userId=user, productId=candidate, addedAt=date)
                    refs, pairs = {"userId": "users", "productId": "products"}, [("userId", "productId")]
                else:
                    row = self.row(next_id, userId=user, shopId=candidate, followedAt=date)
                    refs, pairs = {"userId": "users", "shopId": "shops"}, [("userId", "shopId")]
                self.store.add(kind, row, references=refs, unique_pairs=pairs)
                next_id += 1
            self.commit(kind, {"user": user + 1, "nextId": next_id})
        self.commit(kind, {"user": users + 1, "nextId": next_id}, True)

    def _buyer(self, rng):
        count = self.settings.users
        # Most transactions belong to a small active cohort; many users remain
        # casual. No uniform allocation of ten orders to every account.
        band = rng.choices(((0, .6), (.6, .9), (.9, .99), (.99, 1)), (12, 18, 25, 45))[0]
        lower = min(count, int(count * band[0]) + 1)
        upper = max(lower, min(count, int(count * band[1])))
        return rng.randint(lower, upper)

    def _orders(self):
        s = self.settings
        saved = self.store.checkpoint("orders", {"order": 1, "item": 1, "checkout": 1})
        order_id, item_id, checkout_id = saved["order"], saved["item"], saved["checkout"]
        while order_id <= s.orders:
            rng = self.rng("checkout", checkout_id)
            group_size = min(rng.choices((1, 2, 3), (65, 25, 10))[0], s.orders - order_id + 1, len(self.eligible_shops))
            buyer = self._buyer(rng)
            status = rng.choices(ORDER_STATUSES, (55, 15, 10, 8, 7, 5))[0]
            days = rng.randint(30, 730) if status == "COMPLETED" else rng.randint(6, 20) if status == "DELIVERED" else rng.randint(4, 8) if status == "SHIPPED" else rng.randint(2, 5) if status == "PROCESSING" else rng.randint(1, 3)
            placed = s.reference_time - timedelta(days=days, seconds=rng.randint(0, 86400))
            chosen = set()
            total = Decimal(0)
            for _ in range(group_size):
                count = quota(order_id, s.orders, s.order_items, ITEM_WEIGHTS, minimum=1)
                if count not in self.shop_groups:
                    self.shop_groups[count] = [row for row in self.eligible_shops if row[1] >= count]
                available = self.shop_groups[count]
                if not any(shop_id not in chosen for shop_id, _ in available):
                    # Start the next order in a new checkout when this group
                    # cannot use another shop with enough distinct variants.
                    break
                rank = popularity(rng, len(available)) - 1
                while available[rank][0] in chosen:
                    rank = (rank + 1) % len(available)
                shop_id, variant_count = available[rank]
                chosen.add(shop_id)
                variants = set()
                merchandise = Decimal(0)
                for _ in range(count):
                    slot = popularity(rng, variant_count)
                    while slot in variants:
                        slot = slot % variant_count + 1
                    variants.add(slot)
                    variant = self.catalog.variant(shop_id, slot)
                    quantity = rng.choices((1, 2, 3, 5), (75, 17, 6, 2))[0]
                    line_total = variant["price"] * quantity
                    merchandise += line_total
                    self.store.add("order_items", self.row(item_id, orderId=order_id, productVariantId=variant["id"],
                        productNameSnapshot=variant["name"], variantOptionsSnapshot=json.dumps(variant["options"], ensure_ascii=False),
                        imageUrlSnapshot=variant["image"], unitPriceSnapshot=money(variant["price"]), quantity=quantity,
                        discountAmount="0.00", lineTotal=money(line_total)), references={"orderId": "orders", "productVariantId": "variants"}, unique_pairs=[("orderId", "productVariantId")])
                    self.store.add("shipment_items", self.row(item_id, shipmentId=order_id, orderItemId=item_id, quantity=quantity),
                        references={"shipmentId": "shipments", "orderItemId": "order_items"}, unique_pairs=[("shipmentId", "orderItemId")])
                    if status == "COMPLETED":
                        self.store.candidates.append((item_id, buyer, stamp(placed + timedelta(days=14))))
                    item_id += 1
                shipping = Decimal(rng.choice((15000, 20000, 25000, 30000, 45000)))
                payable = merchandise + shipping
                total += payable
                self.store.add("orders", self.row(order_id, checkoutId=checkout_id, shopId=shop_id,
                    orderNumber=f"DEMO-{order_id:010d}", placedAt=stamp(placed), orderStatus=status,
                    merchandiseTotal=money(merchandise), discountTotal="0.00", shippingFee=money(shipping), payableTotal=money(payable),
                    recipientNameSnapshot=f"Demo User {buyer:06d}", recipientPhoneSnapshot="0000000000",
                    deliveryAddressSnapshot=f"DEMO ADDRESS {buyer:06d}, Synthetic District {buyer % 100}, Test City"),
                    references={"checkoutId": "checkouts", "shopId": "shops"}, unique_pairs=[("checkoutId", "shopId")])
                self.store.contexts.append((order_id, checkout_id, buyer, shop_id, status, stamp(placed), money(payable)))
                self._payment(order_id, payable, status, placed)
                self._shipping(order_id, status, placed)
                order_id += 1
            self.store.add("checkouts", self.row(checkout_id, userId=buyer, placedAt=stamp(placed), currency="VND", payableTotal=money(total), checkoutStatus="COMPLETED"), references={"userId": "users"})
            checkout_id += 1
            self.commit("orders", {"order": order_id, "item": item_id, "checkout": checkout_id})
        self.commit("orders", {"order": order_id, "item": item_id, "checkout": checkout_id}, True)

    def _payment(self, order_id, payable, order_status, placed):
        rng = self.rng("payment", order_id)
        method = rng.choices(("COD", "CREDIT_CARD", "BANK_TRANSFER", "E_WALLET"), (50, 10, 15, 25))[0]
        attempts = 2 if method != "COD" and rng.random() < 0.3 else 1
        for attempt in range(1, attempts + 1):
            identity = order_id * 3 + attempt
            status = "FAILED" if attempt < attempts else "PENDING" if order_status == "PENDING" or method == "COD" and order_status not in ("DELIVERED", "COMPLETED") else "SUCCESS"
            paid = placed + timedelta(days=5) if method == "COD" else placed + timedelta(minutes=15 * attempt)
            self.store.add("payments", self.row(identity, orderId=order_id, paymentMethod=method, providerReference=f"DEMO-PAY-{identity:010d}", amount=money(payable), paymentStatus=status, paidAt=stamp(paid) if status == "SUCCESS" else None), references={"orderId": "orders"})

    def _shipping(self, order_id, order_status, placed):
        stage = {"PENDING": 0, "CONFIRMED": 0, "PROCESSING": 1, "SHIPPED": 3, "DELIVERED": 4, "COMPLETED": 4}[order_status]
        states = ("PENDING", "READY_TO_SHIP", "SHIPPED", "IN_TRANSIT", "DELIVERED")
        self.store.add("shipments", self.row(order_id, orderId=order_id, carrierId=order_id % 3 + 1,
            trackingNumber=f"DEMO-SHIP-{order_id:010d}", shipmentStatus=states[stage], estimatedDeliveryAt=stamp(placed + timedelta(days=8)),
            shippedAt=stamp(placed + timedelta(hours=60)) if stage >= 2 else None,
            deliveredAt=stamp(placed + timedelta(days=5)) if stage == 4 else None), references={"orderId": "orders", "carrierId": "carriers"})
        for index in range(stage + 1):
            self.store.add("shipment_tracking_events", self.row(order_id * 10 + index + 1, shipmentId=order_id,
                status=states[index], title=states[index].replace("_", " ").title(), description="[SYNTHETIC DEMO] Shipping event",
                location=f"Demo Logistics Hub {order_id % 20}", occurredAt=stamp(placed + timedelta(hours=index * 30))), references={"shipmentId": "shipments"})

    def _reviews(self):
        start = self.store.checkpoint("reviews", {"lastItem": 0, "nextId": 1})
        next_id, last = start["nextId"], start["lastItem"]
        rows = self.store.db.execute("SELECT item_id,user_id,created_at FROM review_candidates WHERE item_id>? ORDER BY item_id", (last,))
        for item, user, date in rows:
            if next_id > self.settings.reviews:
                break
            rng = self.rng("review", item)
            self.store.add("reviews", self.row(next_id, orderItemId=item, userId=user, rating=rng.choices((1, 2, 3, 4, 5), (3, 4, 8, 20, 65))[0],
                comment=rng.choice(("[SYNTHETIC DEMO] Product matches the description.", "[SYNTHETIC DEMO] Packaging and delivery were satisfactory.", "[SYNTHETIC DEMO] Test review for pagination and performance.")),
                createdAt=date, imageUrls=[]), references={"orderItemId": "order_items", "userId": "users"}, unique_pairs=[("orderItemId", "orderItemId")])
            next_id += 1
            last = item
            self.commit("reviews", {"lastItem": last, "nextId": next_id})
        self.commit("reviews", {"lastItem": last, "nextId": next_id}, True)
        if next_id - 1 < self.settings.reviews:
            raise CollectorPaused("REVIEW_TARGET_UNREACHABLE: not enough completed unique order items in this scenario")


def generate_private(settings, *, refresh_catalog=False):
    with DatasetLock(settings.output_dir):
        generator = PrivateGenerator(settings)
        try:
            generator.run(refresh_catalog=refresh_catalog)
        finally:
            generator.store.close()
