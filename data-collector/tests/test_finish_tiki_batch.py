import importlib.util
import sqlite3
from pathlib import Path


spec = importlib.util.spec_from_file_location(
    "finish_tiki_batch", Path(__file__).resolve().parents[1] / "scripts/finish_tiki_batch.py"
)
batch = importlib.util.module_from_spec(spec)
spec.loader.exec_module(batch)


def test_failed_and_deferred_images_are_requeued_without_touching_completed():
    with sqlite3.connect(":memory:") as db:
        db.execute("CREATE TABLE download_queue (id INTEGER, status TEXT, attempts INTEGER, retry_after REAL)")
        db.executemany("INSERT INTO download_queue VALUES(?,?,?,?)", [
            (1, "COMPLETED", 1, 0), (2, "FAILED", 3, 0), (3, "RETRY_WAIT", 2, 1000),
        ])
        counts = batch.prepare_image_retry(db, "batch-20000")
        assert counts == {"failed": 1, "deferred": 1}
        assert db.execute("SELECT * FROM download_queue ORDER BY id").fetchall() == [
            (1, "COMPLETED", 1, 0), (2, "PENDING", 0, 0), (3, "PENDING", 0, 0),
        ]
        # Resume after one retry failed: never reset that failure indefinitely.
        db.execute("UPDATE download_queue SET status='FAILED',attempts=1 WHERE id=2")
        assert batch.prepare_image_retry(db, "batch-20000") == counts
        assert db.execute("SELECT status,attempts FROM download_queue WHERE id=2").fetchone() == ("FAILED", 1)


def test_checkpoint_is_complete_json_and_preserves_resume_stage(tmp_path):
    path = tmp_path / "metadata/batch-20000-checkpoint.json"
    checkpoint = {"stage": "RETRYING_IMAGES", "targetProducts": 20000}
    batch.save_checkpoint(path, checkpoint)
    import json
    saved = json.loads(path.read_text(encoding="utf-8"))
    assert saved["stage"] == "RETRYING_IMAGES"
    assert saved["targetProducts"] == 20000
    assert saved["updatedAt"]
    assert not path.with_suffix(".tmp").exists()
