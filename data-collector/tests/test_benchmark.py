import json
import sqlite3
from decimal import Decimal

import pytest

from collector.benchmark.config import BenchmarkSettings
from collector.benchmark.generator import PrivateGenerator, generate_private, quota, ITEM_WEIGHTS, EDGE_WEIGHTS
from collector.benchmark.reports import benchmark_report, validate_benchmark
from collector.benchmark.pipeline import performance_run
from collector.benchmark.store import iter_records
from collector.storage.jsonl import JsonlStore
from collector.storage.state import CrawlState


def scenario(tmp_path):
    catalog = tmp_path / "real-catalog"
    state = CrawlState(catalog)
    store = JsonlStore(state)
    # Offline fixture catalog, never written to the live dataset.
    for shop in range(1, 7):
        record = {"source": "TIKI", "sourceId": str(shop), "sourceShopId": str(shop), "name": f"Fixture Store {shop}",
                  "sourceUrl": f"https://tiki.vn/cua-hang/fixture-{shop}", "collectedAt": "2026-01-01T00:00:00", "dataOrigin": "REAL"}
        store.append("tiki", "shops", str(shop), record, record)
        for position in range(1, 41):
            product_id = shop * 1000 + position
            product = {"source": "TIKI", "sourceId": str(product_id), "sourceProductId": str(product_id), "sourceShopId": str(shop),
                       "name": f"Fixture Product {product_id}", "sourceUrl": f"https://tiki.vn/fixture-p{product_id}.html", "collectedAt": "2026-01-01T00:00:00", "dataOrigin": "REAL", "images": []}
            store.append("tiki", "products", str(product_id), product, product)
            variant_id = f"{product_id}:{product_id + 100000}"
            variant = {**product, "sourceId": variant_id, "sourceVariantId": str(product_id + 100000), "sourceProductId": str(product_id),
                       "price": str(10000 + position * 1000), "currency": "VND", "options": {"Size": str(position)}}
            store.append("tiki", "variants", variant_id, variant, variant)
    state.close()
    return BenchmarkSettings(catalog_dataset=catalog, output_dir=tmp_path / "benchmark", users=20, carts=20, cart_items=100,
                             wishlists=100, follows=100, orders=40, order_items=160, reviews=40, batch_records=60, records_per_file=50, min_free_gb=0)


@pytest.mark.parametrize("rows,total,minimum,weights", [(1, 4, 1, ITEM_WEIGHTS), (40, 160, 1, ITEM_WEIGHTS), (23, 117, 0, EDGE_WEIGHTS), (1000000, 4000000, 1, ITEM_WEIGHTS)])
def test_exact_quota_without_allocation_list(rows, total, minimum, weights):
    assert sum(quota(index, rows, total, weights, minimum) for index in range(1, rows + 1)) == total


def test_private_generator_scope_amounts_counts_and_resume(tmp_path):
    settings = scenario(tmp_path)
    generate_private(settings)
    result = validate_benchmark(settings)
    assert result["valid"], result
    report = benchmark_report(settings)
    assert report["privateComplete"] and not report["fullDatasetComplete"]
    assert report["synthetic"]["order_items"] == 160
    assert report["synthetic"]["shipment_items"] == 160
    assert report["synthetic"]["reviews"] == 40
    assert sum(report["usersByOrderCount"].values()) == 20
    for record in iter_records(settings.output_dir, "users"):
        assert record["email"].endswith("@example.invalid")
        assert record["profileImageUrl"] is None
    before = report["synthetic"]
    generate_private(settings)
    assert benchmark_report(settings)["synthetic"] == before
    assert validate_benchmark(settings)["valid"]


def test_resume_after_committed_batch_is_deterministic(tmp_path):
    settings = scenario(tmp_path)
    generator = PrivateGenerator(settings)
    original = generator.store.flush
    calls = 0

    def stopped():
        nonlocal calls
        original()
        calls += 1
        if calls == 3:
            raise KeyboardInterrupt

    generator.store.flush = stopped
    with pytest.raises(KeyboardInterrupt):
        generator.run()
    generator.store.close()
    generate_private(settings)
    assert validate_benchmark(settings)["valid"]
    actual = list(iter_records(settings.output_dir, "users"))
    other = settings.model_copy(update={"output_dir": tmp_path / "uninterrupted"})
    generate_private(other)
    assert actual == list(iter_records(other.output_dir, "users"))
    assert list(iter_records(settings.output_dir, "order_items")) == list(iter_records(other.output_dir, "order_items"))


def test_broken_fk_and_monetary_value_are_detected(tmp_path):
    settings = scenario(tmp_path)
    generate_private(settings)
    with sqlite3.connect(settings.output_dir / "indexes/benchmark.sqlite") as db:
        db.execute("UPDATE links SET target_id=999999 WHERE kind='cart_items' AND field='productVariantId' AND id=1")
    assert "MISSING_VARIANTS_REFERENCE" in validate_benchmark(settings, deep=False)["errors"]
    path = next((settings.output_dir / "synthetic/order_items").glob("*.jsonl"))
    lines = path.read_text(encoding="utf-8").splitlines()
    record = json.loads(lines[0])
    record["lineTotal"] = str(Decimal(record["lineTotal"]) + 1)
    lines[0] = json.dumps(record)
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    assert "ORDER_ITEM_AMOUNT" in validate_benchmark(settings)["errors"]


def test_catalog_refresh_preserves_foreign_keys_and_adds_only_new_real_rows(tmp_path):
    settings = scenario(tmp_path)
    generate_private(settings)
    with sqlite3.connect(settings.output_dir / "indexes/benchmark.sqlite") as db:
        before = dict(db.execute("SELECT source_id,id FROM catalog_refs WHERE kind='products'"))
    state = CrawlState(settings.catalog_dataset)
    store = JsonlStore(state)
    common = {"source": "TIKI", "dataOrigin": "REAL", "collectedAt": "2026-01-01T00:00:00"}
    shop = {**common, "sourceId": "7", "sourceShopId": "7", "sourceUrl": "https://tiki.vn/cua-hang/fixture-7", "name": "Fixture Store 7"}
    product = {**common, "sourceId": "500", "sourceProductId": "500", "sourceShopId": "7", "sourceUrl": "https://tiki.vn/new-p500.html", "name": "New fixture product", "images": []}
    variant = {**product, "sourceId": "500:100500", "sourceVariantId": "100500", "price": "25000", "currency": "VND", "options": {"Color": "Blue"}}
    for kind, record in (("shops", shop), ("products", product), ("variants", variant)):
        store.append("tiki", kind, record["sourceId"], record, record)
    state.close()
    generate_private(settings, refresh_catalog=True)
    with sqlite3.connect(settings.output_dir / "indexes/benchmark.sqlite") as db:
        after = dict(db.execute("SELECT source_id,id FROM catalog_refs WHERE kind='products'"))
    assert all(after[source_id] == identity for source_id, identity in before.items())
    assert after["500"] > max(before.values())
    assert benchmark_report(settings)["synthetic"]["inventories"] == 241
    assert benchmark_report(settings)["synthetic"]["shop_owners"] == 7
    assert validate_benchmark(settings)["valid"]


def test_shipping_scope_and_quantities_are_checked(tmp_path):
    settings = scenario(tmp_path)
    generate_private(settings)
    with sqlite3.connect(settings.output_dir / "indexes/benchmark.sqlite") as db:
        db.execute("UPDATE links SET target_id=2 WHERE kind='shipment_items' AND id=1 AND field='shipmentId'")
    assert "SHIPMENT_ITEM_WRONG_ORDER" in validate_benchmark(settings, deep=False)["errors"]
    path = next((settings.output_dir / "synthetic/shipment_items").glob("*.jsonl"))
    lines = path.read_text(encoding="utf-8").splitlines()
    record = json.loads(lines[0])
    record["quantity"] += 1
    lines[0] = json.dumps(record)
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    assert "SHIPMENT_ITEM_QUANTITY" in validate_benchmark(settings)["errors"]


def test_pipeline_reports_catalog_gap_when_real_source_pauses(tmp_path):
    settings = scenario(tmp_path)
    state = CrawlState(settings.catalog_dataset)
    state.set_source("tiki", "PAUSED", "manual_action_required")
    state.close()
    result = performance_run(settings, follow_catalog=True)
    assert result["privateComplete"] and not result["fullDatasetComplete"]
    validation = json.loads((settings.output_dir / "metadata/validation.json").read_text())
    assert validation["valid"]
    events = (settings.output_dir / "metadata/crawl_sessions.jsonl").read_text()
    assert '"event": "CATALOG_TARGETS_PENDING"' in events
    assert "PERFORMANCE_TARGETS_REACHED" not in events
