"""Batched durable JSONL writer with a SQLite resume ledger and FK index."""
import json
import os
import re
import sqlite3
from pathlib import Path

from collector.config import StorageSettings
from collector.storage.budget import DiskBudget


class BenchmarkStore:
    def __init__(self, settings):
        self.settings = settings
        self.root = settings.output_dir
        (self.root / "indexes").mkdir(parents=True, exist_ok=True)
        self.db = sqlite3.connect(self.root / "indexes/benchmark.sqlite")
        self.db.row_factory = sqlite3.Row
        self.db.execute("PRAGMA journal_mode=WAL")
        self.db.execute("PRAGMA synchronous=FULL")
        self.db.executescript("""
            CREATE TABLE IF NOT EXISTS records (
                kind TEXT NOT NULL, id INTEGER NOT NULL, path TEXT NOT NULL,
                offset INTEGER NOT NULL, length INTEGER NOT NULL,
                PRIMARY KEY(kind,id)
            );
            CREATE TABLE IF NOT EXISTS files (path TEXT PRIMARY KEY, size INTEGER, count INTEGER);
            CREATE TABLE IF NOT EXISTS checkpoints (phase TEXT PRIMARY KEY, value TEXT);
            CREATE TABLE IF NOT EXISTS links (
                kind TEXT, id INTEGER, field TEXT, target_kind TEXT, target_id INTEGER
            );
            CREATE INDEX IF NOT EXISTS links_target ON links(target_kind,target_id);
            CREATE UNIQUE INDEX IF NOT EXISTS links_source ON links(kind,id,field);
            CREATE TABLE IF NOT EXISTS pairs (
                kind TEXT, left_id INTEGER, right_id INTEGER,
                PRIMARY KEY(kind,left_id,right_id)
            );
            CREATE TABLE IF NOT EXISTS order_context (
                id INTEGER PRIMARY KEY, checkout_id INTEGER, user_id INTEGER,
                shop_id INTEGER, status TEXT, placed_at TEXT, payable TEXT
            );
            CREATE INDEX IF NOT EXISTS order_context_users ON order_context(user_id);
            CREATE TABLE IF NOT EXISTS review_candidates (
                item_id INTEGER PRIMARY KEY, user_id INTEGER, created_at TEXT
            );
        """)
        self.db.commit()
        self.buffers = {}
        self.pending_records = []
        self.pending_links = []
        self.pending_pairs = []
        self.contexts = []
        self.candidates = []
        self.checkpoints = {}
        self.file_state = {row["path"]: [row["size"], row["count"]] for row in self.db.execute("SELECT * FROM files")}
        self.counts = dict(self.db.execute("SELECT kind,COUNT(*) FROM records GROUP BY kind"))
        self._recover()
        self.budget = DiskBudget(self.root, StorageSettings(max_disk_gb=settings.max_disk_gb, min_free_gb=settings.min_free_gb))

    def _recover(self):
        for path in self.root.glob("synthetic/*/*.jsonl"):
            relative = path.relative_to(self.root).as_posix()
            size = self.file_state.get(relative, [0, 0])[0]
            if path.stat().st_size < size:
                raise RuntimeError("Benchmark shard shorter than committed ledger")
            if path.stat().st_size != size:
                with path.open("r+b") as stream:
                    stream.truncate(size)
                    stream.flush()
                    os.fsync(stream.fileno())

    def checkpoint(self, phase, default=None):
        if phase in self.checkpoints:
            return self.checkpoints[phase]
        row = self.db.execute("SELECT value FROM checkpoints WHERE phase=?", (phase,)).fetchone()
        return json.loads(row[0]) if row else default

    def set_checkpoint(self, phase, value):
        self.checkpoints[phase] = value

    def add(self, kind, record, *, references=None, unique_pairs=None):
        if not re.fullmatch(r"[a-z_]+", kind) or record.get("dataOrigin") != "SYNTHETIC":
            raise ValueError("Benchmark records must be explicitly synthetic")
        count = self.counts.get(kind, 0)
        relative = f"synthetic/{kind}/{kind}_{count // self.settings.records_per_file + 1:06d}.jsonl"
        data = (json.dumps(record, ensure_ascii=False, allow_nan=False, separators=(",", ":")) + "\n").encode("utf-8")
        size, file_count = self.file_state.get(relative, [0, 0])
        self.pending_records.append((kind, record["id"], relative, size, len(data)))
        self.buffers.setdefault(relative, bytearray()).extend(data)
        self.file_state[relative] = [size + len(data), file_count + 1]
        self.counts[kind] = count + 1
        self.pending_links.extend((kind, record["id"], field, target_kind, record[field]) for field, target_kind in (references or {}).items() if record.get(field) is not None)
        self.pending_pairs.extend((kind, record[left], record[right]) for left, right in (unique_pairs or []))

    def flush(self):
        if not self.pending_records and not self.checkpoints:
            return
        incoming = sum(len(value) for value in self.buffers.values())
        self.budget.check(incoming)
        try:
            with self.db:
                for relative, data in self.buffers.items():
                    path = self.root / relative
                    path.parent.mkdir(parents=True, exist_ok=True)
                    with path.open("ab") as stream:
                        stream.write(data)
                        stream.flush()
                        os.fsync(stream.fileno())
                    self.db.execute("INSERT OR REPLACE INTO files VALUES(?,?,?)", (relative, *self.file_state[relative]))
                self.db.executemany("INSERT INTO records VALUES(?,?,?,?,?)", self.pending_records)
                self.db.executemany("INSERT INTO links VALUES(?,?,?,?,?)", self.pending_links)
                self.db.executemany("INSERT INTO pairs VALUES(?,?,?)", self.pending_pairs)
                self.db.executemany("INSERT INTO order_context VALUES(?,?,?,?,?,?,?)", self.contexts)
                self.db.executemany("INSERT INTO review_candidates VALUES(?,?,?)", self.candidates)
                self.db.executemany("INSERT OR REPLACE INTO checkpoints VALUES(?,?)", ((key, json.dumps(value)) for key, value in self.checkpoints.items()))
        except BaseException:
            self.file_state = {row["path"]: [row["size"], row["count"]] for row in self.db.execute("SELECT * FROM files")}
            self._recover()
            raise
        self.budget.account(incoming)
        self.buffers.clear()
        self.pending_records.clear()
        self.pending_links.clear()
        self.pending_pairs.clear()
        self.contexts.clear()
        self.candidates.clear()
        self.checkpoints.clear()

    def close(self):
        # Uncommitted memory buffers are replayed from the last checkpoint.
        self.db.close()


def iter_records(root, kind):
    for path in sorted((Path(root) / "synthetic" / kind).glob("*.jsonl")):
        with path.open(encoding="utf-8") as stream:
            for line in stream:
                if line.strip():
                    yield json.loads(line)
