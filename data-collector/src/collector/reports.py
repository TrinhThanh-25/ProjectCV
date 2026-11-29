import hashlib
import json
import sqlite3
from pathlib import Path

from collector.storage.jsonl import iter_jsonl


def report(root: Path, targets: dict) -> dict:
    rows = []
    states = []
    queue = []
    review_coverage = []
    path = root / "indexes" / "crawl_state.sqlite"
    if path.exists():
        with sqlite3.connect(path) as db:
            db.row_factory = sqlite3.Row
            rows = [dict(row) for row in db.execute("SELECT source,kind,COUNT(*) AS count FROM records GROUP BY source,kind")]
            states = [dict(row) for row in db.execute("SELECT * FROM source_state")]
            queue = [dict(row) for row in db.execute("SELECT source,status,COUNT(*) AS count FROM queue GROUP BY source,status")]
            if db.execute("SELECT 1 FROM sqlite_master WHERE type='table' AND name='review_jobs'").fetchone():
                review_coverage = [dict(row) for row in db.execute("SELECT source,status,coverage,reason,COUNT(*) AS products FROM review_jobs GROUP BY source,status,coverage,reason")]
    totals = {}
    for row in rows:
        totals[row["kind"]] = totals.get(row["kind"], 0) + row["count"]
    synthetic = {}
    for folder in (root / "synthetic").glob("*"):
        if folder.is_dir():
            count = 0
            for shard in folder.glob("*.jsonl"):
                with shard.open(encoding="utf-8") as stream:
                    count += sum(1 for line in stream if line.strip())
            synthetic[folder.name] = count
    image_metrics = {}
    image_queue = {}
    path = root / "indexes" / "image_index.sqlite"
    if path.exists():
        with sqlite3.connect(path) as db:
            image_metrics = dict(db.execute("SELECT key,value FROM metrics"))
            image_metrics["unique"] = db.execute("SELECT COUNT(*) FROM images").fetchone()[0]
            if db.execute("SELECT 1 FROM sqlite_master WHERE type='table' AND name='download_queue'").fetchone():
                image_queue = dict(db.execute('SELECT status,COUNT(*) FROM download_queue GROUP BY status'))
    coverage = {kind: {"target": target, "real": totals.get(kind, 0), "synthetic": synthetic.get(kind, 0), "missing": max(0, target - totals.get(kind, 0) - synthetic.get(kind, 0))} for kind, target in targets.items()}
    image_coverage = {"products": 0, "productsWithOneRealImage": 0, "productsWithThreeRealImages": 0, "shops": 0, "shopsWithAvatar": 0, "shopsWithBanner": 0}
    for product in iter_jsonl(root, "products"):
        image_coverage["products"] += 1
        count = sum(1 for image in product.get("images", []) if image.get("sha256") and image.get("localPath") and (root / image["localPath"]).is_file())
        image_coverage["productsWithOneRealImage"] += int(count >= 1)
        image_coverage["productsWithThreeRealImages"] += int(count >= 3)
    for shop in iter_jsonl(root, "shops"):
        image_coverage["shops"] += 1
        for field, metric in [("avatar", "shopsWithAvatar"), ("banner", "shopsWithBanner")]:
            image = shop.get(field) or {}
            image_coverage[metric] += int(bool(image.get("localPath") and (root / image["localPath"]).is_file()))
    result = {"real": rows, "totalReal": totals, "synthetic": synthetic, "coverage": coverage, "images": image_metrics, "imageCoverage": image_coverage, "sources": states, "queue": queue, "diskUsageBytes": sum(path.stat().st_size for path in root.rglob("*") if path.is_file()), "phase": 1, "syntheticCatalogEligible": False}
    result['reviewCoverage'] = review_coverage
    result['imageQueue'] = image_queue
    result['completionPolicy'] = 'product target controls crawl completion; other catalog counts are recommendations'
    (root / "metadata").mkdir(parents=True, exist_ok=True)
    (root / "metadata" / "stats.json").write_text(json.dumps(result, indent=2, ensure_ascii=False), encoding="utf-8")
    return result


def validate(root: Path, *, verify_hash=True) -> dict:
    """Use SQLite lookups instead of loading millions of identities into memory."""
    state_path = root / "indexes" / "crawl_state.sqlite"
    image_path = root / "indexes" / "image_index.sqlite"
    if not state_path.exists():
        return {"valid": False, "errors": {"DATASET_NOT_CREATED": 1}, "checkedRecords": 0}
    errors = {}
    checked = 0

    def fail(code):
        errors[code] = errors.get(code, 0) + 1

    with sqlite3.connect(state_path) as state:
        for kind in ("products", "shops", "variants", "reviews", "categories"):
            for record in iter_jsonl(root, kind):
                checked += 1
                if not all(record.get(key) for key in ("source", "sourceId", "sourceUrl", "collectedAt")) or record.get("dataOrigin") != "REAL":
                    fail("INVALID_REAL_PROVENANCE")
                reference_kind = {"products": "shops", "variants": "products", "reviews": "products"}.get(kind)
                reference_id = record.get("sourceShopId" if kind == "products" else "sourceProductId")
                if reference_kind and reference_id:
                    if not state.execute("SELECT 1 FROM records WHERE source=? AND kind=? AND source_id=?", (record["source"].lower(), reference_kind, reference_id)).fetchone():
                        fail(f"MISSING_{reference_kind.upper()}_REFERENCE")
                if kind == "categories" and record.get("parentSourceCategoryId"):
                    if not state.execute("SELECT 1 FROM records WHERE source=? AND kind='categories' AND source_id=?", (record["source"].lower(), record["parentSourceCategoryId"])).fetchone():
                        fail("MISSING_PARENT_CATEGORY_REFERENCE")
                if kind == 'reviews' and record.get('syntheticUserId') is not None:
                    if not state.execute('SELECT 1 FROM review_users WHERE id=?', (record['syntheticUserId'],)).fetchone():
                        fail('MISSING_SYNTHETIC_REVIEW_USER')
                if kind == "products" and isinstance(record.get("category"), dict) and record["category"].get("sourceCategoryId"):
                    if not state.execute("SELECT 1 FROM records WHERE source=? AND kind='categories' AND source_id=?", (record["source"].lower(), record["category"]["sourceCategoryId"])).fetchone():
                        fail("MISSING_CATEGORY_REFERENCE")
                images = record.get("images", [])
                if kind == "shops":
                    images = [record[field] for field in ("avatar", "banner") if record.get(field)]
                for image in images:
                    local = image.get("localPath")
                    if not local:
                        fail("IMAGE_NOT_DOWNLOADED")
                    elif root.resolve() not in (root / local).resolve().parents or not (root / local).is_file():
                        fail("IMAGE_FILE_MISSING_OR_OUTSIDE_DATASET")
        if image_path.exists():
            from PIL import Image
            with sqlite3.connect(image_path) as images:
                for digest, local in images.execute("SELECT sha256,local_path FROM images"):
                    path = (root / local).resolve()
                    if root.resolve() not in path.parents or not path.is_file():
                        fail("INDEXED_IMAGE_MISSING")
                        continue
                    if verify_hash:
                        with path.open("rb") as stream:
                            if hashlib.file_digest(stream, "sha256").hexdigest() != digest:
                                fail("IMAGE_HASH_MISMATCH")
                    try:
                        with Image.open(path) as image:
                            image.verify()
                    except (OSError, ValueError):
                        fail("IMAGE_CORRUPT")
    if not checked:
        fail("DATASET_EMPTY")
    return {"valid": not errors, "errors": errors, "checkedRecords": checked, "hashVerification": verify_hash, "phase": 1, "transactionalIntegrity": "not applicable: Phase 7 generator not implemented"}


def audit_tiki_privacy(root: Path) -> dict:
    from collector.sources.tiki.privacy import product_image, review_image, violations
    from collector.util.urls import public_url
    checked = 0
    errors = {}
    allowed = {"products", "variants", "shops", "categories", "reviews"}
    for path in (root / "real" / "tiki").glob("*/*/*.jsonl"):
        with path.open(encoding="utf-8") as stream:
            for line in stream:
                if not line.strip():
                    continue
                checked += 1
                record = json.loads(line)
                codes = violations(record)
                if path.parent.name not in allowed:
                    codes.add("NON_CATALOG_RECORD")
                url = public_url(record.get("sourceUrl", ""), hosts=["tiki.vn"])
                if not url:
                    codes.add("NON_PUBLIC_PROVENANCE")
                else:
                    from urllib.parse import urlsplit
                    import re
                    if not re.fullmatch(r"(?:/[^/]+-p\d+\.html|/[^/]+/c\d+/?|/cua-hang/[^/]+/?)", urlsplit(url).path):
                        codes.add("NON_CATALOG_PROVENANCE")
                observed = record.get("observed", record)
                images = observed.get("images", [])
                for image in images:
                    image_url = image.get("sourceUrl") if isinstance(image, dict) else image
                    policy = review_image if path.parent.name == 'reviews' else product_image
                    if not policy(image_url, record.get("sourceUrl", ""), ["tikicdn.com"]):
                        codes.add("NON_REVIEW_IMAGE" if path.parent.name == 'reviews' else "NON_PRODUCT_IMAGE")
                for code in codes:
                    errors[code] = errors.get(code, 0) + 1
    if not checked:
        errors["TIKI_DATASET_EMPTY"] = 1
    return {"valid": not errors, "checkedRecords": checked, "errors": errors,
            "policy": "catalog and public reviews; reviewer labels and attached review photos only, no profiles/avatars/account/contact data"}
