"""Complete private fixtures, then absorb new real catalog records safely."""
import json
import sqlite3
import time
from contextlib import closing

from collector.benchmark.generator import generate_private
from collector.benchmark.reports import benchmark_report, validate_benchmark
from collector.storage.lock import DatasetLock
from collector.util.errors import CollectorPaused
from collector.util.events import Events


def performance_run(settings, *, follow_catalog=False):
    events = Events(settings.output_dir)
    generate_private(settings)
    with DatasetLock(settings.output_dir):
        validation = validate_benchmark(settings)
    folder = settings.output_dir / "metadata"
    (folder / "validation.json").write_text(json.dumps(validation, indent=2), encoding="utf-8")
    if not validation["valid"]:
        raise CollectorPaused("BENCHMARK_VALIDATION_FAILED: see metadata/validation.json")
    events.emit("PRIVATE_BENCHMARK_VALIDATED", checkedRecords=validation["checkedRecords"])
    # Catch up on catalog records collected while millions of private rows were
    # generated. Existing numeric identities/FKs remain unchanged on refresh.
    generate_private(settings, refresh_catalog=True)
    refresh_at = time.monotonic()
    result = benchmark_report(settings)
    while True:
        (folder / "performance-stats.json").write_text(json.dumps(result, indent=2, ensure_ascii=False), encoding="utf-8")
        if result["fullDatasetComplete"]:
            events.emit("PERFORMANCE_TARGETS_REACHED")
            return result
        if not follow_catalog:
            return result
        source_path = settings.catalog_dataset / "indexes/crawl_state.sqlite"
        with closing(sqlite3.connect(f"file:{source_path.as_posix()}?mode=ro", uri=True)) as db:
            real = dict(db.execute("SELECT kind,COUNT(*) FROM records GROUP BY kind"))
            states = [row[0] for row in db.execute("SELECT status FROM source_state")]
        if states and all(status != "RUNNING" for status in states):
            generate_private(settings, refresh_catalog=True)
            result = benchmark_report(settings)
            (folder / "performance-stats.json").write_text(json.dumps(result, indent=2, ensure_ascii=False), encoding="utf-8")
            events.emit("CATALOG_TARGETS_PENDING", states=states, catalogCoverage=result["catalogCoverage"])
            return result
        if time.monotonic() - refresh_at >= 300 and any(real.get(kind, 0) > result["realCatalogSnapshot"].get(kind, 0) for kind in ("products", "variants", "shops")):
            generate_private(settings, refresh_catalog=True)
            refresh_at = time.monotonic()
            result = benchmark_report(settings)
            events.emit("BENCHMARK_CATALOG_REFRESHED", realCounts=real)
        # No requests to marketplace here: only the existing crawler reads it.
        time.sleep(30)
