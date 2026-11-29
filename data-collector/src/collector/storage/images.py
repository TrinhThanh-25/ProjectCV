import asyncio
import hashlib
import json
import sqlite3
import time
import warnings
from pathlib import Path
from uuid import uuid4

import httpx
from PIL import Image, UnidentifiedImageError

from collector.config import CrawlerSettings, StorageSettings
from collector.models import ImageRecord
from collector.storage.budget import DiskBudget
from collector.util.errors import SourceLimited
from collector.util.events import Events, utc_now
from collector.util.urls import public_url
from collector.util.timing import Timings, timed


FORMATS = {"JPEG": ("jpg", "image/jpeg"), "PNG": ("png", "image/png"), "WEBP": ("webp", "image/webp"), "GIF": ("gif", "image/gif"), "AVIF": ("avif", "image/avif")}


class ImageStore:
    def __init__(self, root: Path, storage: StorageSettings, crawler: CrawlerSettings, budget: DiskBudget, events: Events, client=None, timings=None):
        self.root = root
        self.timings = timings if timings is not None else Timings(root)
        self.settings = storage
        self.crawler = crawler
        self.budget = budget
        self.events = events
        self.semaphore = asyncio.Semaphore(crawler.image_concurrency)
        self.client = client or httpx.AsyncClient(timeout=storage.image_timeout_seconds, follow_redirects=False, trust_env=False)
        self.owns_client = client is None
        self.db = sqlite3.connect(root / "indexes" / "image_index.sqlite")
        self.db.row_factory = sqlite3.Row
        self.db.execute('PRAGMA journal_mode=WAL')
        self.db.execute('PRAGMA synchronous=FULL')
        self.db.execute('PRAGMA wal_autocheckpoint=4000')
        self.db.executescript("""
            CREATE TABLE IF NOT EXISTS images (
                sha256 TEXT PRIMARY KEY, local_path TEXT, content_type TEXT,
                width INTEGER, height INTEGER, file_size INTEGER
            );
            CREATE TABLE IF NOT EXISTS urls (
                source TEXT, url TEXT, sha256 TEXT, collected_at TEXT,
                PRIMARY KEY(source,url)
            );
            CREATE TABLE IF NOT EXISTS metrics (key TEXT PRIMARY KEY,value INTEGER);
            CREATE TABLE IF NOT EXISTS download_queue (
                source TEXT, url TEXT, kind TEXT, hosts TEXT,
                status TEXT NOT NULL DEFAULT 'PENDING',
                PRIMARY KEY(source,url)
            );
            CREATE INDEX IF NOT EXISTS download_queue_status ON download_queue(status);
        """)
        columns = {row[1] for row in self.db.execute('PRAGMA table_info(download_queue)')}
        for column, definition in [('attempts', 'INTEGER NOT NULL DEFAULT 0'),
                                   ('retry_after', 'REAL NOT NULL DEFAULT 0'),
                                   ('last_error', 'TEXT'), ('http_status', 'INTEGER')]:
            if column not in columns:
                self.db.execute(f'ALTER TABLE download_queue ADD COLUMN {column} {definition}')
        self.db.execute("UPDATE download_queue SET status='PENDING' WHERE status='PROCESSING'")
        self.db.commit()
        self.worker = None
        self.failure = None
        self.stopping = False

    async def close(self):
        self.stopping = True
        if self.worker:
            self.worker.cancel()
            await asyncio.gather(self.worker, return_exceptions=True)
        if self.owns_client:
            await self.client.aclose()
        self.db.close()

    def start_worker(self):
        if self.worker is None:
            self.worker = asyncio.create_task(self._work())

    def check_failure(self):
        if self.failure is not None:
            raise self.failure

    def pending_count(self):
        return self.db.execute("SELECT COUNT(*) FROM download_queue WHERE status IN ('PENDING','PROCESSING')").fetchone()[0]

    @timed('image_enqueue_total', 'foreground_total')
    async def enqueue(self, source, urls, kind, hosts):
        self.check_failure()
        self.start_worker()
        with self.timings.measure('image_backpressure'):
            while self.crawler.image_queue_blocking and self.pending_count() >= self.crawler.image_queue_max_pending:
                self.check_failure()
                await asyncio.sleep(0.1)
        cached = []
        with self.db:
            for index, candidate in enumerate(dict.fromkeys(urls)):
                url = public_url(candidate, hosts=hosts, image=True)
                if not url:
                    continue
                image = self._cached(source, url)
                if image:
                    cached.append({**image, 'imagePosition': index, 'isPrimary': index == 0})
                else:
                    self.db.execute('INSERT OR IGNORE INTO download_queue(source,url,kind,hosts) VALUES(?,?,?,?)',
                                    (source, url, kind, json.dumps(hosts)))
        return cached

    async def drain(self):
        self.start_worker()
        while self.pending_count():
            self.check_failure()
            await asyncio.sleep(0.1)
        self.check_failure()

    async def _download_job(self, job):
        details = {}
        image = await self.download(job['source'], job['url'], job['kind'], json.loads(job['hosts']),
                                    failure_details=details)
        self.timings.count('images_completed' if image else 'images_failed')
        retry = not image and details.get('retryable', False) and job['attempts'] < self.crawler.image_max_attempts
        delay = min(3600, self.crawler.image_retry_cooldown_seconds * 2 ** max(0, job['attempts'] - 1))
        status = 'COMPLETED' if image else 'RETRY_WAIT' if retry else 'FAILED'
        with self.db:
            self.db.execute('UPDATE download_queue SET status=?,retry_after=?,last_error=?,http_status=? '
                            'WHERE source=? AND url=?',
                            (status, time.time() + delay if retry else 0, details.get('errorType'),
                             details.get('httpStatus'), job['source'], job['url']))
        if retry:
            self.timings.count('images_deferred')

    def _claim_image_jobs(self, count):
        with self.db:
            jobs = list(self.db.execute("SELECT * FROM download_queue WHERE status='PENDING' ORDER BY rowid LIMIT ?",
                                        (count,)))
            if len(jobs) < count:
                jobs += list(self.db.execute("SELECT * FROM download_queue WHERE status='RETRY_WAIT' AND retry_after<=? "
                                             'AND attempts<? ORDER BY retry_after,rowid LIMIT ?',
                                             (time.time(), self.crawler.image_max_attempts, count - len(jobs))))
            self.db.executemany("UPDATE download_queue SET status='PROCESSING',attempts=attempts+1 WHERE source=? AND url=?",
                                [(job['source'], job['url']) for job in jobs])
        return [{**dict(job), 'attempts': job['attempts'] + 1} for job in jobs]

    async def _work(self):
        tasks = set()
        try:
            while not self.stopping:
                # Refill each released slot immediately; a slow image cannot hold a whole batch.
                for job in self._claim_image_jobs(self.crawler.image_concurrency - len(tasks)):
                    tasks.add(asyncio.create_task(self._download_job(job)))
                if not tasks:
                    await asyncio.sleep(0.1)
                    continue
                done, tasks = await asyncio.wait(tasks, return_when=asyncio.FIRST_COMPLETED)
                # Retrieve every exception so a source limit stops all workers together.
                failures = [task.exception() for task in done if not task.cancelled()]
                failure = next((exc for exc in failures if exc is not None), None)
                if failure is not None:
                    raise failure
        except BaseException as exc:
            for task in tasks:
                task.cancel()
            await asyncio.gather(*tasks, return_exceptions=True)
            with self.db:
                self.db.execute("UPDATE download_queue SET status='PENDING' WHERE status='PROCESSING'")
            if not isinstance(exc, asyncio.CancelledError):
                self.failure = exc

    async def collect(self, source: str, urls: list[str], kind: str, hosts: list[str]) -> list[dict]:
        results = []
        # Bounded batches: never create an unbounded task list for a catalog.
        size = self.crawler.image_concurrency
        for start in range(0, len(urls), size):
            tasks = [asyncio.create_task(self.download(source, url, kind, hosts)) for url in urls[start:start + size]]
            try:
                values = await asyncio.gather(*tasks)
            except BaseException:
                for task in tasks:
                    task.cancel()
                await asyncio.gather(*tasks, return_exceptions=True)
                raise
            for index, value in enumerate(values, start):
                if value:
                    results.append({**value, "imagePosition": index, "isPrimary": index == 0})
        return results

    def _cached(self, source: str, url: str) -> dict | None:
        row = self.db.execute("SELECT i.*,u.collected_at FROM urls u JOIN images i ON i.sha256=u.sha256 WHERE u.source=? AND u.url=?", (source, url)).fetchone()
        if not row or not (self.root / row["local_path"]).is_file():
            return None
        return ImageRecord(source=source, sourceUrl=url, localPath=row["local_path"], sha256=row["sha256"], contentType=row["content_type"], width=row["width"], height=row["height"], fileSize=row["file_size"], collectedAt=row["collected_at"]).model_dump()

    @timed('image_download_total', 'background_total')
    async def download(self, source: str, url: str, kind: str, hosts: list[str], *, failure_details=None) -> dict | None:
        if kind not in {"products", "variants", "shops", "reviews", "categories", "brands"}:
            raise ValueError("Unsupported image kind")
        url = public_url(url, hosts=hosts, image=True)
        if not url:
            return None
        cached = self._cached(source, url)
        if cached:
            return cached
        async with self.semaphore:
            folder = self.root / "images" / kind
            folder.mkdir(parents=True, exist_ok=True)
            temporary = folder / f"{uuid4().hex}.part"
            try:
                with self.timings.measure('image_fetch', 'background'):
                    await self._fetch(url, hosts, temporary)
                with self.timings.measure('image_verify_decode', 'background'):
                    with warnings.catch_warnings():
                        warnings.simplefilter("error", Image.DecompressionBombWarning)
                        with Image.open(temporary) as img:
                            img.verify()
                        with Image.open(temporary) as img:
                            img.load()
                            width, height, format_name = img.width, img.height, img.format
                if format_name not in FORMATS:
                    raise ValueError("Unsupported image format")
                with self.timings.measure('image_hash', 'background'):
                    with temporary.open("rb") as stream:
                        digest = hashlib.file_digest(stream, "sha256").hexdigest()
                existing = self.db.execute("SELECT * FROM images WHERE sha256=?", (digest,)).fetchone()
                extension, content_type = FORMATS[format_name]
                destination = self.root / existing["local_path"] if existing else folder / digest[:2] / f"{digest}.{extension}"
                destination.parent.mkdir(parents=True, exist_ok=True)
                file_size = temporary.stat().st_size
                duplicate = bool(existing and destination.exists())
                if duplicate:
                    temporary.unlink()
                else:
                    temporary.replace(destination)
                    self.budget.account(file_size)
                relative = destination.relative_to(self.root).as_posix()
                collected_at = utc_now()
                with self.timings.measure('image_index_commit', 'background'), self.db:
                    self.db.execute("INSERT OR REPLACE INTO images VALUES(?,?,?,?,?,?)", (digest, relative, content_type, width, height, file_size))
                    self.db.execute("INSERT OR REPLACE INTO urls VALUES(?,?,?,?)", (source, url, digest, collected_at))
                    for metric in ["downloaded", "duplicates_skipped" if duplicate else "unique_saved"]:
                        self.db.execute("INSERT INTO metrics VALUES(?,1) ON CONFLICT(key) DO UPDATE SET value=value+1", (metric,))
                return self._cached(source, url)
            except (httpx.HTTPError, UnidentifiedImageError, ValueError, OSError, Image.DecompressionBombError, Image.DecompressionBombWarning) as exc:
                status = exc.response.status_code if isinstance(exc, httpx.HTTPStatusError) else None
                details = {'errorType': type(exc).__name__, 'httpStatus': status,
                           'retryable': isinstance(exc, httpx.TransportError) or status is not None and status >= 500}
                if failure_details is not None:
                    failure_details.update(details)
                self.events.emit("IMAGE_DOWNLOAD_WARNING", source=source, errorType=type(exc).__name__,
                                 httpStatus=status, retryable=details['retryable'])
                return None
            finally:
                self.budget.release(temporary.as_posix())
                temporary.unlink(missing_ok=True)

    async def _fetch(self, url: str, hosts: list[str], temporary: Path):
        for attempt in range(self.crawler.image_retry_attempts):
            target = url
            try:
                for _ in range(5):
                    async with self.client.stream("GET", target) as response:
                        if response.status_code in {401, 403, 429}:
                            # Finish pending requests and pause the source; never rotate hosts/proxies.
                            raise SourceLimited(f"IMAGE_HTTP_{response.status_code}")
                        if response.is_redirect:
                            target = public_url(response.headers.get("location", ""), target, hosts, image=True)
                            if not target:
                                raise ValueError("Image redirect not public/allowed")
                            continue
                        response.raise_for_status()
                        if not response.headers.get("content-type", "").lower().startswith("image/"):
                            raise ValueError("Response is not an image")
                        length = 0
                        digest_limit = int(self.settings.max_image_mb * 1024**2)
                        with temporary.open("wb") as stream:
                            async for chunk in response.aiter_bytes():
                                length += len(chunk)
                                if length > digest_limit:
                                    raise ValueError("Image size limit")
                                self.budget.reserve(temporary.as_posix(), length)
                                stream.write(chunk)
                        if length == 0:
                            raise ValueError("Zero-byte image")
                        return
                raise ValueError("Too many image redirects")
            except SourceLimited as exc:
                http_status = int(str(exc).rsplit('_', 1)[1])
                event = "IMAGE_ACCESS_DENIED" if http_status in {401, 403} else "IMAGE_RATE_LIMIT_REQUIRED"
                self.events.emit(event, httpStatus=http_status, backoffSeconds=self.crawler.retry_base_seconds * 2**attempt)
                await asyncio.sleep(self.crawler.retry_base_seconds * 2**attempt)
                # Returning control to orchestrator stops all further image/page work.
                raise
            except (httpx.TransportError, httpx.HTTPStatusError) as exc:
                if isinstance(exc, httpx.HTTPStatusError) and exc.response.status_code < 500:
                    raise
                if attempt + 1 == self.crawler.image_retry_attempts:
                    raise
                await asyncio.sleep(self.crawler.retry_base_seconds * 2**attempt)
