from collector.reports import report, validate
from collector.storage.jsonl import JsonlStore
from collector.storage.state import CrawlState
from collector.util.events import Events


def test_reference_validation_and_catalog_synthesis_gate(tmp_path):
    state = CrawlState(tmp_path)
    store = JsonlStore(state)
    product = {"source": "SHOPEE", "sourceId": "2", "sourceProductId": "2", "sourceShopId": "1", "sourceUrl": "https://shopee.vn/product/1/2", "collectedAt": "2026-10-02T00:00:00+00:00", "dataOrigin": "REAL", "images": []}
    store.append("shopee", "products", "2", product, product)
    assert not validate(tmp_path)["valid"]
    shop = {"source": "SHOPEE", "sourceId": "1", "sourceShopId": "1", "sourceUrl": "https://shopee.vn/shop/1", "collectedAt": product["collectedAt"], "dataOrigin": "REAL"}
    store.append("shopee", "shops", "1", shop, shop)
    state.set_source("shopee", "DISCOVERY_DRAINED", "seed_frontier_drained")
    assert validate(tmp_path)["valid"]
    result = report(tmp_path, {"products": 200000})
    assert result["coverage"]["products"]["missing"] == 199999
    assert not result["syntheticCatalogEligible"]
    state.close()


def test_secret_fields_rejected_by_logger(tmp_path):
    import pytest
    with pytest.raises(ValueError):
        Events(tmp_path).emit("TEST", access_token="never-log")


def test_empty_dataset_is_not_reported_complete_or_valid(tmp_path):
    state = CrawlState(tmp_path)
    state.close()
    result = validate(tmp_path)
    assert not result["valid"]
    assert result["errors"]["DATASET_EMPTY"] == 1
