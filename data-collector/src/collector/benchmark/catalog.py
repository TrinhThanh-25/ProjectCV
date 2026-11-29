"""Freeze committed public records while the live crawler keeps appending."""
import hashlib
import json
import os
import sqlite3
from contextlib import closing
from decimal import Decimal, InvalidOperation
from functools import lru_cache

from collector.util.errors import CollectorPaused
from collector.storage.image_refs import ImageReferences


class CatalogIndex:
    def __init__(self, store):
        self.store = store
        self.settings = store.settings
        self.db = store.db
        self.db.executescript("""
            CREATE TABLE IF NOT EXISTS catalog_refs (
                kind TEXT, id INTEGER, source TEXT, source_id TEXT, payload TEXT,
                shop_id INTEGER, product_id INTEGER, price TEXT, currency TEXT,
                shop_rank INTEGER,
                PRIMARY KEY(kind,id), UNIQUE(kind,source,source_id)
            );
            CREATE INDEX IF NOT EXISTS catalog_shop_rank ON catalog_refs(kind,shop_id,shop_rank);
            CREATE TABLE IF NOT EXISTS catalog_shops (id INTEGER PRIMARY KEY,count INTEGER);
            CREATE TABLE IF NOT EXISTS catalog_variants (rank INTEGER PRIMARY KEY,id INTEGER,shop_id INTEGER,shop_rank INTEGER);
        """)
        self.db.commit()

    def prepare(self, refresh=False):
        if refresh or not self.store.checkpoint("catalog_ready", False):
            source = self.settings.catalog_dataset / "indexes/crawl_state.sqlite"
            if not source.is_file():
                raise CollectorPaused("REAL_CATALOG_REQUIRED: collect public products/variants first")
            snapshot = self.store.root / "indexes/catalog_source_snapshot.sqlite"
            if refresh or not snapshot.is_file():
                temporary = snapshot.with_suffix(".part.sqlite")
                with closing(sqlite3.connect(f"file:{source.as_posix()}?mode=ro", uri=True)) as live, closing(sqlite3.connect(temporary)) as frozen:
                    live.backup(frozen)
                os.replace(temporary, snapshot)
            with closing(sqlite3.connect(snapshot)) as frozen, ImageReferences(self.settings.catalog_dataset) as images, self.db:
                if not refresh:
                    self.db.execute("DELETE FROM catalog_refs")
                self.db.execute("DELETE FROM catalog_shops")
                self.db.execute("DELETE FROM catalog_variants")
                for kind in ("categories", "shops", "products", "variants"):
                    rows = frozen.execute("SELECT source,source_id,path,offset,length FROM records WHERE kind=? ORDER BY source,source_id", (kind,))
                    index = self.db.execute("SELECT COALESCE(MAX(id),0) FROM catalog_refs WHERE kind=?", (kind,)).fetchone()[0]
                    for source_name, source_id, relative, offset, length in rows:
                        if refresh and self.resolve(kind, source_name, source_id):
                            continue
                        path = (self.settings.catalog_dataset / relative).resolve()
                        if self.settings.catalog_dataset.resolve() not in path.parents:
                            raise ValueError("Catalog record path escapes dataset")
                        with path.open("rb") as stream:
                            stream.seek(offset)
                            record = images.resolve(json.loads(stream.read(length)))
                        if record.get("dataOrigin") != "REAL":
                            raise ValueError("Catalog snapshot accepts real public records only")
                        shop_id = product_id = price = currency = None
                        if kind == "products":
                            shop_id = self.resolve("shops", source_name, record.get("sourceShopId"))
                        elif kind == "variants":
                            product_id = self.resolve("products", source_name, record.get("sourceProductId"))
                            if not product_id:
                                # The live writer commits children before their
                                # parent. A snapshot can catch a partial bundle.
                                # Only complete catalog relationships are frozen.
                                continue
                            parent = self.db.execute("SELECT shop_id FROM catalog_refs WHERE kind='products' AND id=?", (product_id,)).fetchone()
                            shop_id = parent[0] if parent else None
                            try:
                                observed = Decimal(str(record.get("price")))
                                if observed.is_finite() and observed > 0 and record.get("currency") == "VND":
                                    price, currency = str(observed), "VND"
                            except InvalidOperation:
                                pass
                        index += 1
                        self.db.execute("INSERT INTO catalog_refs VALUES(?,?,?,?,?,?,?,?,?,NULL)",
                                        (kind, index, source_name, source_id, json.dumps(record, ensure_ascii=False), shop_id, product_id, price, currency))
                # Dense per-shop ranks permit random access without OFFSET or
                # loading all variants/products into RAM.
                self.db.execute("""
                    WITH ranked AS (
                        SELECT id,ROW_NUMBER() OVER(PARTITION BY shop_id ORDER BY id) AS r
                        FROM catalog_refs WHERE kind='variants' AND price IS NOT NULL AND shop_id IS NOT NULL
                    ) UPDATE catalog_refs SET shop_rank=(SELECT r FROM ranked WHERE ranked.id=catalog_refs.id)
                    WHERE kind='variants'
                """)
                self.db.execute("INSERT INTO catalog_shops SELECT shop_id,COUNT(*) FROM catalog_refs WHERE kind='variants' AND shop_rank IS NOT NULL GROUP BY shop_id")
                self.db.execute("INSERT INTO catalog_variants SELECT ROW_NUMBER() OVER(ORDER BY id),id,shop_id,shop_rank FROM catalog_refs WHERE kind='variants' AND shop_rank IS NOT NULL")
                self.db.execute("INSERT OR REPLACE INTO checkpoints VALUES('catalog_ready','true')")
                self.db.execute("INSERT OR REPLACE INTO checkpoints VALUES('catalog_exported','false')")
            self._export()
        elif not self.store.checkpoint("catalog_exported", False):
            self._export()
        self.counts = dict(self.db.execute("SELECT kind,COUNT(*) FROM catalog_refs GROUP BY kind"))
        self.usable_variants = self.db.execute("SELECT COUNT(*) FROM catalog_refs WHERE kind='variants' AND shop_rank IS NOT NULL").fetchone()[0]

    def resolve(self, kind, source, source_id):
        if source_id is None:
            return None
        row = self.db.execute("SELECT id FROM catalog_refs WHERE kind=? AND source=? AND source_id=?", (kind, source, str(source_id))).fetchone()
        return row[0] if row else None

    def _export(self):
        handles = {}
        try:
            for kind in ("categories", "shops", "products", "variants"):
                folder = self.store.root / "catalog" / kind
                folder.mkdir(parents=True, exist_ok=True)
                for row in self.db.execute("SELECT id,source,source_id,payload FROM catalog_refs WHERE kind=? ORDER BY id", (kind,)):
                    part = (row[0] - 1) // self.settings.records_per_file + 1
                    key = (kind, part)
                    if key not in handles:
                        # Flush/close the previous shard to bound open handles.
                        for handle in handles.values():
                            handle.flush()
                            os.fsync(handle.fileno())
                            handle.close()
                        handles.clear()
                        path = folder / f"{kind}_{part:06d}.jsonl"
                        if path.is_file():
                            self.store.budget.account(-path.stat().st_size)
                        handles[key] = path.open("w", encoding="utf-8")
                    value = {"benchmarkId": row[0], "source": row[1].upper(), "sourceId": row[2], "dataOrigin": "REAL", "observed": json.loads(row[3])}
                    line = json.dumps(value, ensure_ascii=False, separators=(",", ":")) + "\n"
                    size = len(line.encode("utf-8"))
                    self.store.budget.check(size)
                    handles[key].write(line)
                    self.store.budget.account(size)
        finally:
            for handle in handles.values():
                handle.flush()
                os.fsync(handle.fileno())
                handle.close()
        with self.db:
            self.db.execute("INSERT OR REPLACE INTO checkpoints VALUES('catalog_exported','true')")

    @lru_cache(maxsize=4096)
    def variant(self, shop_id, rank):
        row = self.db.execute("SELECT id,product_id,price,payload FROM catalog_refs WHERE kind='variants' AND shop_id=? AND shop_rank=?", (shop_id, rank)).fetchone()
        if not row:
            raise ValueError("Variant rank missing from frozen catalog")
        record = json.loads(row[3])
        parent = self.db.execute("SELECT payload FROM catalog_refs WHERE kind='products' AND id=?", (row[1],)).fetchone()
        product = json.loads(parent[0])
        return {"id": row[0], "productId": row[1], "price": Decimal(row[2]), "name": product["name"],
                "options": record.get("options") or {"variant": record.get("name")},
                "image": next((image["localPath"] for image in record.get("images", []) if image.get("localPath")), None)}

    def global_variant(self, rank):
        row = self.db.execute("SELECT shop_id,shop_rank FROM catalog_variants WHERE rank=?", (rank,)).fetchone()
        return self.variant(*row)

    def manifest(self):
        path = self.store.root / "indexes/catalog_source_snapshot.sqlite"
        with path.open("rb") as stream:
            digest = hashlib.file_digest(stream, "sha256").hexdigest()
        return {"counts": self.counts, "usableVndVariants": self.usable_variants,
                "snapshotSha256": digest, "imageRoot": str(self.settings.catalog_dataset),
                "catalogDefaults": "none; source catalog never receives fabricated fields",
                "importMapping": "benchmarkId maps public identities to numeric transaction FKs"}
