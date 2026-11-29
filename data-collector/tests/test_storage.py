import json

import pytest

from collector.storage.jsonl import JsonlStore, iter_jsonl
from collector.storage.lock import DatasetLock
from collector.storage.state import CrawlState


def record(index):
    return {"source": "SHOPEE", "sourceId": str(index), "sourceProductId": str(index), "name": f"Fixture {index}", "sourceUrl": f"https://shopee.vn/product/100/{index}", "collectedAt": "2026-10-02T00:00:00+00:00", "dataOrigin": "REAL", "images": []}


def test_one_hundred_fixture_records_rotation_and_restart(tmp_path):
    state = CrawlState(tmp_path)
    store = JsonlStore(state, records_per_file=17)
    for index in range(100):
        item = record(index)
        assert store.append("shopee", "products", str(index), item, item)
    state.close()
    state = CrawlState(tmp_path)
    store = JsonlStore(state, records_per_file=17)
    for index in range(100):
        assert not store.append("shopee", "products", str(index), record(index), record(index))
    assert len(list(iter_jsonl(tmp_path, "products"))) == 100
    assert len(list((tmp_path / "real/shopee/normalized/products").glob("*.jsonl"))) == 6
    # Same source IDs on other platforms MUST remain separate.
    item = {**record(1), "source": "LAZADA"}
    assert store.append("lazada", "products", "1", item, item)
    assert len(list(iter_jsonl(tmp_path, "products"))) == 101
    state.close()


def test_recover_uncommitted_jsonl_tail(tmp_path):
    state = CrawlState(tmp_path)
    store = JsonlStore(state)
    store.append("shopee", "products", "1", record(1), record(1))
    path = next((tmp_path / "real/shopee/normalized/products").glob("*.jsonl"))
    size = path.stat().st_size
    with path.open("ab") as stream:
        stream.write(b'{"uncommitted":true}\n{"broken":')
    store.recover()
    assert path.stat().st_size == size
    assert list(iter_jsonl(tmp_path, "products"))[0]["sourceId"] == "1"
    state.close()


def test_queue_resume_and_dedup(tmp_path):
    state = CrawlState(tmp_path)
    assert state.enqueue("shopee", "https://shopee.vn/product/100/201", "product")
    assert not state.enqueue("shopee", "https://shopee.vn/product/100/201", "product")
    first = state.claim("shopee")
    state.close()  # emulate an abrupt stop with PROCESSING still in SQLite
    state = CrawlState(tmp_path)
    state.recover("shopee")
    resumed = state.claim("shopee")
    assert first["id"] == resumed["id"]
    state.finish(resumed["id"], "COMPLETED")
    assert state.claim("shopee") is None
    state.set_source("shopee", "PAUSED", "test_limit")
    assert state.db.execute("SELECT status FROM source_state").fetchone()[0] == "PAUSED"
    state.close()


def test_process_lock(tmp_path):
    with DatasetLock(tmp_path):
        with pytest.raises(RuntimeError, match="DATASET_IN_USE"):
            with DatasetLock(tmp_path):
                pass


def test_discovery_is_not_starved_by_related_product_frontier(tmp_path):
    state = CrawlState(tmp_path)
    state.enqueue("tiki", "https://tiki.vn/books/c8322", "discovery")
    state.enqueue("tiki", "https://tiki.vn/book-p123.html", "product")
    state.enqueue("tiki", "https://tiki.vn/book-p124.html", "product")
    assert state.claim("tiki")["kind"] == "product"
    assert state.claim("tiki", "discovery")["kind"] == "discovery"
    assert state.claim("tiki", "discovery")["kind"] == "product"
    state.close()

