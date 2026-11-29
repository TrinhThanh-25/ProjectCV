import json
import sqlite3
from contextlib import closing
from collections import Counter
from datetime import datetime
from decimal import Decimal

from collector.benchmark.store import iter_records


def benchmark_report(settings):
    path = settings.output_dir / "indexes/benchmark.sqlite"
    if not path.is_file():
        return {"privateComplete": False, "fullDatasetComplete": False, "reason": "BENCHMARK_NOT_CREATED"}
    with closing(sqlite3.connect(f"file:{path.as_posix()}?mode=ro", uri=True)) as db:
        # Counts and checkpoints must describe the same committed batch even
        # when the private writer is advancing concurrently.
        db.execute("BEGIN")
        counts = dict(db.execute("SELECT kind,COUNT(*) FROM records GROUP BY kind"))
        catalog = dict(db.execute("SELECT kind,COUNT(*) FROM catalog_refs GROUP BY kind"))
        phases = {name: json.loads(value) for name, value in db.execute("SELECT phase,value FROM checkpoints")}
        statuses = dict(db.execute("SELECT status,COUNT(*) FROM order_context GROUP BY status"))
        # Histograms use grouped SQLite queries, never a million-record Python list.
        activities = dict(db.execute("SELECT bucket,COUNT(*) FROM (SELECT CASE WHEN n<=2 THEN '0-2' WHEN n<=10 THEN '3-10' WHEN n<=50 THEN '11-50' ELSE '51+' END AS bucket FROM (SELECT u.id,COUNT(o.id) AS n FROM records u LEFT JOIN order_context o ON o.user_id=u.id WHERE u.kind='users' GROUP BY u.id)) GROUP BY bucket")) if counts.get("users") else {}
    targets = {kind: getattr(settings, kind) for kind in ("users", "orders", "order_items", "carts", "cart_items", "wishlists", "follows", "reviews")}
    private_coverage = {kind: {"target": value, "synthetic": counts.get(kind, 0), "missing": max(0, value - counts.get(kind, 0))} for kind, value in targets.items()}
    real_coverage = {kind: {"target": getattr(settings, "target_" + kind), "realSnapshot": catalog.get(kind, 0), "missing": max(0, getattr(settings, "target_" + kind) - catalog.get(kind, 0))} for kind in ("products", "variants", "shops")}
    private_complete = all(value["missing"] == 0 for value in private_coverage.values())
    return {"privateComplete": private_complete, "fullDatasetComplete": private_complete and all(value["missing"] == 0 for value in real_coverage.values()),
            "synthetic": counts, "realCatalogSnapshot": catalog, "privateCoverage": private_coverage, "catalogCoverage": real_coverage,
            "orderStatuses": statuses, "usersByOrderCount": activities, "checkpoints": phases,
            "catalogPolicy": "No synthetic public products/shops/variants while real sources are viable"}


def validate_benchmark(settings, *, deep=True):
    errors = Counter()
    checked = 0
    path = settings.output_dir / "indexes/benchmark.sqlite"
    if not path.is_file():
        return {"valid": False, "errors": {"BENCHMARK_NOT_CREATED": 1}}
    with closing(sqlite3.connect(f"file:{path.as_posix()}?mode=ro", uri=True)) as db:
        missing = db.execute("""
            SELECT l.target_kind,COUNT(*) FROM links l
            LEFT JOIN records r ON r.kind=l.target_kind AND r.id=l.target_id
            LEFT JOIN catalog_refs c ON c.kind=l.target_kind AND c.id=l.target_id
            WHERE r.id IS NULL AND c.id IS NULL GROUP BY l.target_kind
        """).fetchall()
        for kind, count in missing:
            errors[f"MISSING_{kind.upper()}_REFERENCE"] += count
        wrong_shop = db.execute("""
            SELECT COUNT(*) FROM links v
            JOIN links o ON o.kind=v.kind AND o.id=v.id AND o.field='orderId'
            JOIN catalog_refs c ON c.kind='variants' AND c.id=v.target_id
            JOIN order_context ctx ON ctx.id=o.target_id
            WHERE v.kind='order_items' AND v.field='productVariantId' AND c.shop_id!=ctx.shop_id
        """).fetchone()[0]
        if wrong_shop:
            errors["ORDER_ITEM_WRONG_SHOP"] += wrong_shop
        wrong_shipping = db.execute("""
            SELECT COUNT(*) FROM links item
            JOIN links shipment ON shipment.kind=item.kind AND shipment.id=item.id AND shipment.field='shipmentId'
            JOIN links item_order ON item_order.kind='order_items' AND item_order.id=item.target_id AND item_order.field='orderId'
            JOIN links shipment_order ON shipment_order.kind='shipments' AND shipment_order.id=shipment.target_id AND shipment_order.field='orderId'
            WHERE item.kind='shipment_items' AND item.field='orderItemId'
            AND item_order.target_id!=shipment_order.target_id
        """).fetchone()[0]
        if wrong_shipping:
            errors["SHIPMENT_ITEM_WRONG_ORDER"] += wrong_shipping
        wrong_review = db.execute("""
            SELECT COUNT(*) FROM links item
            JOIN links u ON u.kind=item.kind AND u.id=item.id AND u.field='userId'
            LEFT JOIN review_candidates c ON c.item_id=item.target_id
            WHERE item.kind='reviews' AND item.field='orderItemId'
            AND (c.item_id IS NULL OR c.user_id!=u.target_id)
        """).fetchone()[0]
        if wrong_review:
            errors["REVIEW_WRONG_OWNER_OR_NOT_COMPLETED"] += wrong_review
        counts = dict(db.execute("SELECT kind,COUNT(*) FROM records GROUP BY kind"))
        for kind in ("users", "orders", "order_items", "carts", "cart_items", "wishlists", "follows", "reviews"):
            if counts.get(kind, 0) != getattr(settings, kind):
                errors["TARGET_COUNT_" + kind.upper()] += 1
        if counts.get("shipments", 0) != settings.orders or counts.get("shipment_items", 0) != settings.order_items:
            errors["SHIPPING_COUNT"] += 1
        if deep:
            # Each shard is streamed. Scope/totals use the existing on-disk
            # index rather than keeping millions of orders/items in memory.
            db.execute("CREATE TEMP TABLE item_totals(order_id INTEGER PRIMARY KEY,total TEXT)")
            db.execute("CREATE TEMP TABLE checkout_totals(checkout_id INTEGER PRIMARY KEY,total TEXT)")
            db.execute("CREATE TEMP TABLE item_quantities(item_id INTEGER PRIMARY KEY,quantity INTEGER)")
            running_order, running_total = None, Decimal(0)
            for item in iter_records(settings.output_dir, "order_items"):
                checked += 1
                expected = Decimal(item["unitPriceSnapshot"]) * item["quantity"] - Decimal(item["discountAmount"])
                if item["quantity"] < 1 or expected != Decimal(item["lineTotal"]):
                    errors["ORDER_ITEM_AMOUNT"] += 1
                db.execute("INSERT INTO item_quantities VALUES(?,?)", (item["id"], item["quantity"]))
                if running_order is not None and running_order != item["orderId"]:
                    db.execute("INSERT INTO item_totals VALUES(?,?)", (running_order, str(running_total)))
                    running_total = Decimal(0)
                running_order = item["orderId"]
                running_total += expected
            if running_order is not None:
                db.execute("INSERT INTO item_totals VALUES(?,?)", (running_order, str(running_total)))
            running_checkout, running_total = None, Decimal(0)
            for order in iter_records(settings.output_dir, "orders"):
                checked += 1
                value = db.execute("SELECT total FROM item_totals WHERE order_id=?", (order["id"],)).fetchone()
                expected = Decimal(order["merchandiseTotal"]) - Decimal(order["discountTotal"]) + Decimal(order["shippingFee"])
                if not value or Decimal(value[0]) != Decimal(order["merchandiseTotal"]) or expected != Decimal(order["payableTotal"]):
                    errors["ORDER_AMOUNT"] += 1
                if running_checkout is not None and running_checkout != order["checkoutId"]:
                    db.execute("INSERT INTO checkout_totals VALUES(?,?)", (running_checkout, str(running_total)))
                    running_total = Decimal(0)
                running_checkout = order["checkoutId"]
                running_total += expected
            if running_checkout is not None:
                db.execute("INSERT INTO checkout_totals VALUES(?,?)", (running_checkout, str(running_total)))
            for checkout in iter_records(settings.output_dir, "checkouts"):
                checked += 1
                value = db.execute("SELECT total FROM checkout_totals WHERE checkout_id=?", (checkout["id"],)).fetchone()
                if not value or Decimal(value[0]) != Decimal(checkout["payableTotal"]):
                    errors["CHECKOUT_AMOUNT"] += 1
            for payment in iter_records(settings.output_dir, "payments"):
                checked += 1
                context = db.execute("SELECT payable FROM order_context WHERE id=?", (payment["orderId"],)).fetchone()
                if not context or Decimal(context[0]) != Decimal(payment["amount"]):
                    errors["PAYMENT_AMOUNT"] += 1
                if bool(payment["paidAt"]) != (payment["paymentStatus"] == "SUCCESS"):
                    errors["PAYMENT_TIMESTAMP"] += 1
            for kind in ("users", "addresses", "carts", "cart_items", "wishlists", "follows", "reviews", "shipments", "shipment_items", "shipment_tracking_events"):
                for record in iter_records(settings.output_dir, kind):
                    checked += 1
                    if record.get("dataOrigin") != "SYNTHETIC":
                        errors["WRONG_PRIVATE_ORIGIN"] += 1
                    if kind == "users" and (not record["email"].endswith("@example.invalid") or record.get("profileImageUrl")):
                        errors["PRIVATE_IDENTITY_POLICY"] += 1
                    if kind == "reviews" and record.get("imageUrls"):
                        errors["REVIEW_IMAGE_POLICY"] += 1
                    if kind == "cart_items" and record["quantity"] < 1:
                        errors["CART_QUANTITY"] += 1
                    if kind == "shipment_items":
                        expected = db.execute("SELECT quantity FROM item_quantities WHERE item_id=?", (record["orderItemId"],)).fetchone()
                        if not expected or record["quantity"] != expected[0]:
                            errors["SHIPMENT_ITEM_QUANTITY"] += 1
                    for key in ("placedAt", "paidAt", "createdAt", "occurredAt", "followedAt", "addedAt", "deliveredAt", "shippedAt"):
                        if record.get(key) and datetime.fromisoformat(record[key]) > settings.reference_time:
                            errors["FUTURE_EVENT_TIMESTAMP"] += 1
    return {"valid": not errors, "errors": dict(errors), "checkedRecords": checked, "deep": deep,
            "catalogTargetCompletion": "reported separately; successful private validation does not imply real catalog targets are met"}
