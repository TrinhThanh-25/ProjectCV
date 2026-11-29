import json
import os
import re
from contextlib import contextmanager, ExitStack
from pathlib import Path

from collector.storage.state import CrawlState
from collector.util.timing import timed


class JsonlStore:
    """fsync both raw/normalized shards before committing a SQLite write ledger.

    After a crash, uncommitted tails are truncated using that ledger. One writer
    must own the dataset (enforced by DatasetLock in the CLI).
    """
    def __init__(self, state: CrawlState, records_per_file: int = 20000, max_file_bytes: int = 64 * 1024**2):
        self.state = state
        self.timings = state.timings
        self.root = state.root
        self.limit = records_per_file
        self.byte_limit = max_file_bytes
        self.last_written_bytes = 0
        self.recover()

    def recover(self) -> None:
        sizes = {row["path"]: row["size"] for row in self.state.db.execute("SELECT path,size FROM shards")}
        paths = list((self.root / "real").glob("*/*/*/*.jsonl")) + list((self.root / "synthetic/review_users").glob("*.jsonl"))
        for path in paths:
            relative = path.relative_to(self.root).as_posix()
            size = sizes.get(relative, 0)
            if path.stat().st_size < size:
                raise RuntimeError("Dataset shard is shorter than its committed ledger; restore backup")
            if path.stat().st_size != size:
                with path.open("r+b") as stream:
                    stream.truncate(size)
                    stream.flush()
                    os.fsync(stream.fileno())

    def _path(self, source: str, layer: str, kind: str, size: int) -> tuple[Path, str]:
        if not re.fullmatch(r"[a-z][a-z0-9_]*", source) or not re.fullmatch(r"[a-z][a-z0-9_]*", kind):
            raise ValueError("Invalid dataset path component")
        folder = self.root / "real" / source / layer / kind
        folder.mkdir(parents=True, exist_ok=True)
        prefix = folder.relative_to(self.root).as_posix() + "/"
        last = self.state.db.execute("SELECT * FROM shards WHERE path>=? AND path<? ORDER BY path DESC LIMIT 1", (prefix, prefix + "\uffff")).fetchone()
        index = int(Path(last["path"]).stem.rsplit("_", 1)[1]) if last else 1
        if last and (last["count"] >= self.limit or last["size"] + size > self.byte_limit):
            index += 1
        path = folder / f"{kind}_{index:06d}.jsonl"
        return path, path.relative_to(self.root).as_posix()

    def append(self, source: str, kind: str, source_id: str, raw: dict, normalized: dict) -> bool:
        return bool(self.append_many(source, kind, [(source_id, raw, normalized)]))

    @contextmanager
    def durable_writes(self):
        """Flush each touched shard once, before its caller commits the ledger."""
        with ExitStack() as stack:
            streams = {}

            def write(path, data):
                if path not in streams:
                    streams[path] = stack.enter_context(path.open('ab'))
                stream = streams[path]
                offset = stream.tell()
                stream.write(data)
                return offset

            yield write
            for stream in streams.values():
                with self.timings.measure('jsonl_write_fsync'):
                    stream.flush()
                    os.fsync(stream.fileno())

    @timed('record_write', 'foreground_total')
    def append_many(self, source: str, kind: str, entries) -> list[str]:
        self.last_written_bytes = 0
        pending, seen = [], set()
        for source_id, raw, normalized in entries:
            if source_id in seen or self.state.exists(source, kind, source_id):
                continue
            seen.add(source_id)
            # Encode before opening a transaction; invalid input cannot leave a
            # partially written page or advance its checkpoint.
            pending.append((source_id, [(layer, (json.dumps(record, ensure_ascii=False, allow_nan=False) + '\n').encode('utf-8'))
                                       for layer, record in [('raw', raw), ('normalized', normalized)]]))
        if not pending:
            return []
        try:
            written = 0
            with self.state.db:
                with self.durable_writes() as write:
                    for source_id, layers in pending:
                        final = None
                        for layer, data in layers:
                            written += len(data)
                            path, relative = self._path(source, layer, kind, len(data))
                            offset = write(path, data)
                            self.state.db.execute("INSERT INTO shards VALUES(?,?,1) ON CONFLICT(path) DO UPDATE SET size=excluded.size,count=shards.count+1", (relative, offset + len(data)))
                            final = (relative, offset, len(data))
                        self.state.db.execute("INSERT INTO records VALUES(?,?,?,?,?,?)", (source, kind, source_id, *final))
            self.last_written_bytes = written
        except BaseException:
            self.recover()
            raise
        return [source_id for source_id, _ in pending]


def iter_jsonl(root: Path, kind: str | None = None):
    """Stream the common schema only, never double-count raw records."""
    pattern = f"*/normalized/{kind or '*' }/*.jsonl"
    from collector.storage.image_refs import ImageReferences
    with ImageReferences(root) as images:
        for path in sorted((root / "real").glob(pattern)):
            with path.open(encoding="utf-8") as stream:
                for line in stream:
                    if line.strip():
                        yield images.resolve(json.loads(line))
