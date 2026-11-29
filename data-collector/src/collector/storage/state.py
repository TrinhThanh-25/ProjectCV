import sqlite3
import time
from pathlib import Path

from collector.util.events import utc_now
from collector.util.timing import Timings, timed


class CrawlState:
    def __init__(self, root: Path, timings=None):
        self.root = root.resolve()
        self.timings = timings if timings is not None else Timings(self.root)
        (self.root / "indexes").mkdir(parents=True, exist_ok=True)
        self.db = sqlite3.connect(self.root / "indexes" / "crawl_state.sqlite")
        self.db.row_factory = sqlite3.Row
        self.db.execute("PRAGMA journal_mode=WAL")
        self.db.execute("PRAGMA synchronous=FULL")
        # Keep every commit durable; avoid repeatedly checkpointing small WALs.
        self.db.execute("PRAGMA wal_autocheckpoint=4000")
        self.db.executescript("""
            CREATE TABLE IF NOT EXISTS queue (
                id INTEGER PRIMARY KEY, source TEXT NOT NULL, url TEXT NOT NULL,
                kind TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'PENDING',
                attempts INTEGER NOT NULL DEFAULT 0, reason TEXT, source_id_hint TEXT,
                priority INTEGER NOT NULL DEFAULT 2,
                UNIQUE(source, url)
            );
            CREATE INDEX IF NOT EXISTS queue_status ON queue(source, status, id);
            CREATE TABLE IF NOT EXISTS records (
                source TEXT, kind TEXT, source_id TEXT, path TEXT, offset INTEGER,
                length INTEGER, PRIMARY KEY(source, kind, source_id)
            );
            CREATE TABLE IF NOT EXISTS shards (
                path TEXT PRIMARY KEY, size INTEGER NOT NULL, count INTEGER NOT NULL
            );
            CREATE INDEX IF NOT EXISTS records_kind ON records(kind);
            CREATE TABLE IF NOT EXISTS source_state (
                source TEXT PRIMARY KEY, status TEXT, reason TEXT, updated_at TEXT
            );
            CREATE TABLE IF NOT EXISTS review_jobs (
                source TEXT, product_id TEXT, url TEXT, status TEXT DEFAULT 'PENDING',
                last_page INTEGER, coverage TEXT, reason TEXT, next_url TEXT,
                PRIMARY KEY(source,product_id)
            );
            CREATE INDEX IF NOT EXISTS review_job_status ON review_jobs(source,status);
            CREATE TABLE IF NOT EXISTS review_users (
                user_key TEXT PRIMARY KEY, id INTEGER UNIQUE, path TEXT,
                offset INTEGER, length INTEGER
            );
        """)
        columns = {row[1] for row in self.db.execute("PRAGMA table_info(queue)")}
        if "source_id_hint" not in columns:
            self.db.execute("ALTER TABLE queue ADD COLUMN source_id_hint TEXT")
        if "priority" not in columns:
            self.db.execute("ALTER TABLE queue ADD COLUMN priority INTEGER NOT NULL DEFAULT 2")
            self.db.execute("UPDATE queue SET priority=CASE kind WHEN 'product' THEN 0 WHEN 'shop' THEN 1 ELSE 2 END")
        self.db.execute("CREATE INDEX IF NOT EXISTS queue_priority ON queue(source,status,priority,id)")
        self.db.execute("CREATE INDEX IF NOT EXISTS queue_kind ON queue(source,status,kind,id)")
        review_columns = {row[1] for row in self.db.execute('PRAGMA table_info(review_jobs)')}
        if 'retry_after' not in review_columns:
            self.db.execute('ALTER TABLE review_jobs ADD COLUMN retry_after REAL NOT NULL DEFAULT 0')
        if 'retry_failures' not in review_columns:
            self.db.execute('ALTER TABLE review_jobs ADD COLUMN retry_failures INTEGER NOT NULL DEFAULT 0')
        self.db.commit()

    def recover(self, source: str) -> None:
        with self.db:
            self.db.execute("UPDATE queue SET status='PENDING' WHERE source=? AND status='PROCESSING'", (source,))
            self.db.execute("UPDATE review_jobs SET status='PENDING' WHERE source=? AND status='PROCESSING'", (source,))

    @timed('review_enqueue')
    def enqueue_review(self, source, product_id, url):
        with self.db:
            self.db.execute("INSERT OR IGNORE INTO review_jobs(source,product_id,url) VALUES(?,?,?)", (source, product_id, url))

    @timed('review_claim')
    def claim_review(self, source, include_retries=True, max_retry_failures=None):
        with self.db:
            row = self.db.execute("""SELECT j.* FROM review_jobs j
                JOIN records r ON r.source=j.source AND r.kind='products' AND r.source_id=j.product_id
                WHERE j.source=? AND (j.status='PENDING' OR
                    (? AND j.status='RETRY_WAIT' AND j.retry_after<=?
                     AND (? IS NULL OR j.retry_failures<?)))
                ORDER BY CASE j.status WHEN 'PENDING' THEN 0 ELSE 1 END,j.rowid LIMIT 1""",
                (source, include_retries, time.time(), max_retry_failures, max_retry_failures)).fetchone()
            if row:
                self.db.execute("UPDATE review_jobs SET status='PROCESSING' WHERE source=? AND product_id=?", (source,row['product_id']))
        return dict(row) if row else None

    @timed('review_checkpoint')
    def finish_review(self, source, product_id, status, coverage, reason=None, page=None, next_url=None):
        with self.db:
            self.db.execute("UPDATE review_jobs SET status=?,coverage=?,reason=?,last_page=?,next_url=? WHERE source=? AND product_id=?",
                            (status,coverage,reason,page,next_url,source,product_id))
            if status == 'COMPLETED' and coverage == 'COMPLETE':
                self.db.execute('UPDATE review_jobs SET retry_after=0,retry_failures=0 WHERE source=? AND product_id=?',
                                (source, product_id))

    def defer_review(self, source, product_id, reason, cooldown_seconds):
        """Retain the durable cursor and schedule a bounded later UI retry."""
        with self.db:
            previous = self.db.execute('SELECT retry_failures FROM review_jobs WHERE source=? AND product_id=?',
                                       (source, product_id)).fetchone()[0]
            delay = min(3600, cooldown_seconds * 2 ** min(previous, 6))
            self.db.execute("UPDATE review_jobs SET status='RETRY_WAIT',coverage='IN_PROGRESS',reason=?,"
                            'retry_after=?,retry_failures=retry_failures+1 WHERE source=? AND product_id=?',
                            (reason, time.time() + delay, source, product_id))
        return delay

    def next_review_retry(self, source, max_retry_failures=None):
        return self.db.execute("SELECT MIN(retry_after) FROM review_jobs WHERE source=? AND status='RETRY_WAIT' "
                               'AND (? IS NULL OR retry_failures<?)',
                               (source, max_retry_failures, max_retry_failures)).fetchone()[0]

    def retry_failed_products(self, source, max_attempts):
        """Requeue failed products only when the runner has exhausted fresh work."""
        with self.db:
            return self.db.execute("UPDATE queue SET status='PENDING' WHERE source=? AND kind='product' "
                                   "AND status='FAILED' AND attempts<? AND reason IN "
                                   "('public_parser_missing_required_fields','NAVIGATION_FAILED',"
                                   "'CONTENT_NAVIGATION_FAILED','SOURCE_SERVER_ERROR')",
                                   (source, max_attempts)).rowcount

    @timed('url_enqueue')
    def enqueue(self, source: str, url: str, kind: str, source_id_hint: str | None = None) -> bool:
        with self.db:
            row = self.db.execute("INSERT OR IGNORE INTO queue(source,url,kind,source_id_hint,priority) VALUES(?,?,?,?,?)", (source, url, kind, source_id_hint, {"product": 0, "shop": 1}.get(kind, 2)))
            if source_id_hint:
                self.db.execute("UPDATE queue SET source_id_hint=COALESCE(source_id_hint,?) WHERE source=? AND url=?", (source_id_hint, source, url))
        return row.rowcount > 0

    @timed('frontier_checkpoint')
    def enqueue_many(self, source: str, links: list[tuple[str, str]]) -> None:
        with self.db:
            self.db.executemany("INSERT OR IGNORE INTO queue(source,url,kind,priority) VALUES(?,?,?,?)", ((source, url, kind, {"product": 0, "shop": 1}.get(kind, 2)) for url, kind in links))

    @timed('url_claim')
    def claim(self, source: str, prefer_kind: str | None = None):
        with self.db:
            row = None
            if prefer_kind:
                row = self.db.execute("SELECT * FROM queue WHERE source=? AND status='PENDING' AND kind=? ORDER BY id LIMIT 1", (source, prefer_kind)).fetchone()
            if row is None:
                row = self.db.execute("SELECT * FROM queue WHERE source=? AND status='PENDING' ORDER BY priority,id LIMIT 1", (source,)).fetchone()
            if row:
                self.db.execute("UPDATE queue SET status='PROCESSING', attempts=attempts+1 WHERE id=?", (row["id"],))
        return dict(row) if row else None

    @timed('url_checkpoint')
    def finish(self, queue_id: int, status: str, reason: str | None = None) -> None:
        if status not in {"PENDING", "COMPLETED", "FAILED", "SKIPPED"}:
            raise ValueError("Unknown queue status")
        with self.db:
            self.db.execute("UPDATE queue SET status=?,reason=? WHERE id=?", (status, reason, queue_id))

    def set_source(self, source: str, status: str, reason: str) -> None:
        with self.db:
            self.db.execute("INSERT OR REPLACE INTO source_state VALUES(?,?,?,?)", (source, status, reason, utc_now()))

    def exists(self, source: str, kind: str, source_id: str) -> bool:
        return self.db.execute("SELECT 1 FROM records WHERE source=? AND kind=? AND source_id=?", (source, kind, source_id)).fetchone() is not None

    def counts(self) -> list[dict]:
        return [dict(row) for row in self.db.execute("SELECT source,kind,COUNT(*) AS count FROM records GROUP BY source,kind")]

    def close(self) -> None:
        self.db.close()
