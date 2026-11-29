import shutil
from pathlib import Path

from collector.config import StorageSettings
from collector.util.errors import StorageLimit


class DiskBudget:
    def __init__(self, root: Path, settings: StorageSettings):
        self.root = root
        self.maximum = int(settings.max_disk_gb * 1024**3)
        self.minimum_free = int(settings.min_free_gb * 1024**3)
        self.used = sum(path.stat().st_size for path in root.rglob("*") if path.is_file())
        self.reserved = {}
        self.auxiliary = self._auxiliary_size()

    def _auxiliary_size(self) -> int:
        # Account for growing SQLite WAL/queue and logs without rescanning the
        # entire multi-GB image pool on every request.
        return sum(path.stat().st_size for folder in ("indexes", "metadata", "debug/html") for path in (self.root / folder).glob("*") if path.is_file())

    def check(self, incoming: int = 0) -> None:
        size = self._auxiliary_size()
        self.used += size - self.auxiliary
        self.auxiliary = size
        if self.used + sum(self.reserved.values()) + incoming >= self.maximum or shutil.disk_usage(self.root).free - incoming < self.minimum_free:
            raise StorageLimit("STORAGE_LIMIT_WARNING: increase storage budget or free disk space and rerun")

    def reserve(self, key: str, size: int) -> None:
        previous = self.reserved.pop(key, 0)
        try:
            self.check(size)
        except BaseException:
            self.reserved[key] = previous
            raise
        self.reserved[key] = size

    def release(self, key: str) -> None:
        self.reserved.pop(key, None)

    def account(self, written: int) -> None:
        self.used += written
