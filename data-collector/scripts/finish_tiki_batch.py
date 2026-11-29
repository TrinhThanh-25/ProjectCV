"""Finish the configured product target, retry failed images once, and stop."""
import argparse
import asyncio
import json
import sqlite3
from pathlib import Path

from collector.config import load_settings
from collector.runner import Runner
from collector.storage.lock import DatasetLock
from collector.util.events import utc_now


def prepare_image_retry(db, batch_name):
    # The marker and requeue share one transaction, so resuming never resets
    # exhausted image attempts a second time for the same batch.
    with db:
        db.execute("CREATE TABLE IF NOT EXISTS image_retry_batches "
                   "(name TEXT PRIMARY KEY, failed_count INTEGER, deferred_count INTEGER, prepared_at TEXT)")
        existing = db.execute("SELECT failed_count,deferred_count FROM image_retry_batches WHERE name=?",
                              (batch_name,)).fetchone()
        if existing:
            return {"failed": existing[0], "deferred": existing[1]}
        counts = dict(db.execute("SELECT status,COUNT(*) FROM download_queue GROUP BY status"))
        failed, deferred = counts.get("FAILED", 0), counts.get("RETRY_WAIT", 0)
        db.execute("UPDATE download_queue SET status='PENDING',attempts=0,retry_after=0 "
                   "WHERE status IN ('FAILED','RETRY_WAIT')")
        db.execute("INSERT INTO image_retry_batches VALUES(?,?,?,?)",
                   (batch_name, failed, deferred, utc_now()))
    return {"failed": failed, "deferred": deferred}


def snapshot(root):
    result = {}
    for filename, key, query in [
        ("crawl_state.sqlite", "records", "SELECT kind,COUNT(*) FROM records GROUP BY kind"),
        ("image_index.sqlite", "imageQueue", "SELECT status,COUNT(*) FROM download_queue GROUP BY status"),
    ]:
        path = root / "indexes" / filename
        with sqlite3.connect(path.resolve().as_uri() + "?mode=ro", uri=True) as db:
            result[key] = dict(db.execute(query))
            if key == "imageQueue":
                result["uniqueImages"] = db.execute("SELECT COUNT(*) FROM images").fetchone()[0]
    return result


def save_checkpoint(path, checkpoint):
    path.parent.mkdir(parents=True, exist_ok=True)
    checkpoint["updatedAt"] = utc_now()
    temporary = path.with_suffix(".tmp")
    temporary.write_text(json.dumps(checkpoint, indent=2), encoding="utf-8")
    temporary.replace(path)


async def finish(settings, checkpoint_path, checkpoint):
    runner = Runner(settings, Path(checkpoint["selectorDir"]))
    try:
        count = runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='products'").fetchone()[0]
        if count < checkpoint["targetProducts"]:
            checkpoint["stage"] = "CRAWLING"
            save_checkpoint(checkpoint_path, checkpoint)
            await runner.crawl(["tiki"])
            count = runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='products'").fetchone()[0]
            if count < checkpoint["targetProducts"]:
                raise RuntimeError("PRODUCT_TARGET_NOT_REACHED")
        checkpoint["stage"] = "RETRYING_IMAGES"
        save_checkpoint(checkpoint_path, checkpoint)
        # This is one fresh attempt for every failed/deferred URL. Permanent
        # failures remain FAILED rather than causing an endless retry cycle.
        settings.crawler.image_max_attempts = 1
        checkpoint["imageRetry"] = prepare_image_retry(runner.images.db, checkpoint["batchName"])
        save_checkpoint(checkpoint_path, checkpoint)
        runner.events.emit("BATCH_IMAGE_RETRY_STARTED", **checkpoint["imageRetry"])
        await runner.images.drain()
        runner.state.set_source("tiki", "PAUSED", "product_target_and_image_retry_finished")
        runner.events.emit("BATCH_FINISHED", target=checkpoint["targetProducts"], products=count)
    finally:
        await runner.close()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--config", type=Path, default=Path(__file__).resolve().parents[1] / "config/tiki.yaml")
    args = parser.parse_args()
    settings = load_settings(args.config)
    target = settings.targets["products"]
    batch_name = f"products-{target}-image-retry-v1"
    root = settings.storage.dataset_dir
    path = root / "metadata" / f"batch-{target}-checkpoint.json"
    with DatasetLock(root):
        checkpoint = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
        if checkpoint.get("stage") == "COMPLETE":
            print("BATCH_ALREADY_COMPLETE", flush=True)
            return
        checkpoint.update({"batchName": batch_name, "targetProducts": target,
                           "selectorDir": str(args.config.resolve().parent / "selectors"),
                           "resumePolicy": "wait_for_user_before_50000"})
        checkpoint.setdefault("startedAt", utc_now())
        try:
            asyncio.run(finish(settings, path, checkpoint))
        except BaseException as exc:
            checkpoint["interruptedStage"] = checkpoint.get("stage")
            checkpoint["stage"] = "PAUSED"
            checkpoint["errorType"] = type(exc).__name__
            checkpoint.update(snapshot(root))
            save_checkpoint(path, checkpoint)
            print(f"BATCH_PAUSED: {type(exc).__name__}; checkpoint preserved", flush=True)
            raise SystemExit(130 if isinstance(exc, KeyboardInterrupt) else 1) from None
        # All writer connections are closed. Flush the SQLite WALs as well.
        for filename in ("crawl_state.sqlite", "image_index.sqlite"):
            with sqlite3.connect(root / "indexes" / filename) as db:
                db.execute("PRAGMA wal_checkpoint(TRUNCATE)")
        checkpoint["stage"] = "COMPLETE"
        checkpoint.pop("errorType", None)
        checkpoint.pop("interruptedStage", None)
        checkpoint.update(snapshot(root))
        checkpoint["finishedAt"] = utc_now()
        save_checkpoint(path, checkpoint)
        print(json.dumps(checkpoint, indent=2), flush=True)


if __name__ == "__main__":
    main()
