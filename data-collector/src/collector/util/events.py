import json
import time
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path


def utc_now() -> str:
    return datetime.now(timezone.utc).isoformat()


class Events:
    """Only callers' explicit, non-secret fields are accepted; never log exceptions verbatim."""
    def __init__(self, root: Path):
        self.root = root
        (root / "metadata").mkdir(parents=True, exist_ok=True)
        self.collected = Counter()
        self.last_flush = time.monotonic()

    def emit(self, event: str, **fields) -> None:
        forbidden = ("password", "cookie", "token", "authorization", "session_id", "secret")
        if any(any(word in key.lower() for word in forbidden) for key in fields):
            raise ValueError("Secret fields must not be logged")
        if event == "RECORD_COLLECTED":
            self.collected[(fields.get('source'), fields.get('kind'))] += int(fields.get('inserted', False))
            if sum(self.collected.values()) >= 100 or time.monotonic() - self.last_flush >= 10:
                self.flush()
            return
        entry = {"event": event, "timestamp": utc_now(), **fields}
        line = json.dumps(entry, ensure_ascii=False)
        print(line, flush=True)
        name = "errors.jsonl" if event.endswith(("ERROR", "WARNING", "REQUIRED")) else "crawl_sessions.jsonl"
        with (self.root / "metadata" / name).open("a", encoding="utf-8") as stream:
            stream.write(line + "\n")

    def flush(self):
        counts = self.collected
        self.collected = Counter()
        self.last_flush = time.monotonic()
        for (source, kind), count in counts.items():
            if count:
                self.emit('RECORDS_COLLECTED', source=source, kind=kind, count=count)
