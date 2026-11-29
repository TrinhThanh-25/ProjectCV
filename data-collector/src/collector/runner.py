import asyncio
import html as html_escape
import json
import random
from itertools import islice
from pathlib import Path
from urllib.parse import quote, urljoin, urlsplit

from playwright.async_api import Error, TimeoutError as PlaywrightTimeout

from collector.browser.chrome import ChromeBrowser
from collector.browser.policy import RobotsPolicy
from collector.browser.verification import page_obstacle, page_obstacle_legacy, wait_for_manual_action
from collector.config import Settings
from collector.sources.lazada.source import LazadaSource
from collector.sources.shopee.source import ShopeeSource
from collector.sources.tiki.source import TikiSource
from collector.storage.budget import DiskBudget
from collector.storage.images import ImageStore
from collector.storage.jsonl import JsonlStore
from collector.storage.state import CrawlState
from collector.storage.review_users import ReviewUsers
from collector.util.errors import CollectorPaused, ParseFailure, SourceLimited, StorageLimit
from collector.util.events import Events, utc_now
from collector.util.urls import public_url
from collector.util.timing import Timings, timed


SOURCE_CLASSES = {"shopee": ShopeeSource, "lazada": LazadaSource, "tiki": TikiSource}
PRIVATE_PATHS = ("/user/", "/buyer/", "/cart", "/checkout", "/customer/", "/account/", "/order/", "/orders/", "/messages", "/payment/", "/purchase")


class Runner:
    def __init__(self, settings: Settings, selector_dir: Path):
        self.settings = settings
        self.selector_dir = selector_dir
        self.root = settings.storage.dataset_dir
        self.events = Events(self.root)
        self.timings = Timings(self.root, enabled=settings.crawler.collect_timings,
                               interval_seconds=settings.crawler.timing_flush_seconds)
        self.state = CrawlState(self.root, timings=self.timings)
        self.store = JsonlStore(self.state, settings.storage.records_per_file, int(settings.storage.max_file_mb * 1024**2))
        self.budget = DiskBudget(self.root, settings.storage)
        self.images = ImageStore(self.root, settings.storage, settings.crawler, self.budget, self.events, timings=self.timings)
        self.review_users = ReviewUsers(self.store, self.budget)
        self.robots = RobotsPolicy(self.events)
        self.optimization_audits_remaining = settings.crawler.verify_optimization_pages
        self.obstacle_audits_remaining = settings.crawler.verify_optimization_pages * 2
        self.review_delay_floor_seconds = 0

    async def close(self):
        await self.images.close()
        await self.robots.close()
        self.events.flush()
        self.timings.flush(force=True)
        self.state.close()

    async def crawl(self, names: list[str], limit_products=None, seed_urls=None, max_pages=None, retry_failed=False, retry_partial_reviews=False):
        (self.root / "metadata" / "sources.json").write_text(json.dumps({"priority": names, "realFirst": True, "phase": 1, "syntheticAllowed": False}, indent=2), encoding="utf-8")
        async with ChromeBrowser(self.settings.browser, self.events) as chrome:
            page = await chrome.context.new_page()
            for name in names:
                if name not in SOURCE_CLASSES or name not in self.settings.sources:
                    raise ValueError(f"Unconfigured source: {name}")
                source = SOURCE_CLASSES[name](self.settings.sources[name], self.selector_dir / f"{name}.yaml")
                self.state.recover(name)
                if retry_failed:
                    with self.state.db:
                        self.state.db.execute("UPDATE queue SET status='PENDING',attempts=0 WHERE source=? AND status='FAILED'", (name,))
                if retry_partial_reviews:
                    with self.state.db:
                        self.state.db.execute("UPDATE review_jobs SET status='PENDING',next_url=NULL WHERE source=? AND status='PARTIAL'", (name,))
                seeds = list(seed_urls or source.settings.seed_urls)
                seeds += [urljoin(source.settings.base_url, source.settings.search_template.format(keyword=quote(keyword))) for keyword in source.settings.search_keywords]
                for seed in seeds:
                    url = public_url(seed, hosts=source.settings.product_hosts)
                    if url:
                        self.state.enqueue(name, url, source.classify(url) or "discovery")
                self.state.set_source(name, "RUNNING", "phase_1")
                if name == "tiki" and self.settings.crawl.collect_reviews and self.settings.crawl.backfill_existing_reviews:
                    self._enqueue_review_backfill(name)
                try:
                    await self._source(page, source, limit_products, max_pages)
                    status = self.state.db.execute("SELECT status FROM source_state WHERE source=?", (name,)).fetchone()[0]
                    if status == "PAUSED":
                        # A dry-run/user limit must not trigger fallback while this
                        # real source is still viable.
                        return
                    if status == "TARGET_REACHED":
                        return
                except StorageLimit as exc:
                    self.state.set_source(name, "PAUSED", "storage_limit")
                    self.events.emit("STORAGE_LIMIT_WARNING", source=name)
                    raise exc
                except SourceLimited:
                    self.state.set_source(name, "TEMPORARILY_LIMITED", "public_access_or_rate_limit")
                    self.events.emit("SOURCE_TEMPORARILY_LIMITED", source=name, nextSourceEligible=True, syntheticEligible=False)
                    # Next REAL source may be tried; a temporary limit does not unlock synthetic.
                    continue
                except CollectorPaused:
                    self.state.set_source(name, "PAUSED", "manual_action_or_transient_failure")
                    raise
                except BaseException:
                    self.state.set_source(name, "PAUSED", "interrupted")
                    raise

    @timed('robots_check')
    async def _allowed(self, url):
        return await self.robots.allowed(url)

    @timed('retry_backoff')
    async def _backoff(self, attempt):
        await asyncio.sleep(self.settings.crawler.retry_base_seconds * 2**attempt)

    async def _capture_content(self, page, attempt):
        try:
            with self.timings.measure('html_capture'):
                return await page.content()
        except Error as exc:
            if 'Unable to retrieve content because the page is navigating and changing the content' not in str(exc):
                raise
            self.timings.count('content_navigation_retries')
            if attempt + 1 == self.settings.crawler.retry_attempts:
                raise CollectorPaused('CONTENT_NAVIGATION_FAILED: checkpoint preserved') from None
            await self._backoff(attempt)
            return None

    async def _obstacle(self, page, selectors):
        with self.timings.measure('obstacle_check'):
            reason = await page_obstacle(page, selectors)
        if self.obstacle_audits_remaining:
            with self.timings.measure('optimization_obstacle_validation'):
                previous = await page_obstacle_legacy(page, selectors)
            if reason != previous:
                self.timings.count('optimization_obstacle_mismatches')
                raise CollectorPaused('OPTIMIZATION_OBSTACLE_MISMATCH: checkpoint preserved')
            self.timings.count('optimization_obstacle_matches')
            self.obstacle_audits_remaining -= 1
        if reason is None and page is not None:
            from collector.sources.tiki.dialogs import acknowledge_product_information
            if await acknowledge_product_information(page):
                self.timings.count('product_information_notices_acknowledged')
                self.events.emit('PRODUCT_INFORMATION_NOTICE_ACKNOWLEDGED', source='tiki')
                return await page_obstacle(page, selectors)
        return reason

    @timed('navigate_total', 'foreground_total')
    async def _navigate(self, page, url, source):
        if source.name == "tiki" and not source.is_catalog_host(url):
            return None, "NON_CATALOG_HOST"
        if any(urlsplit(url).path.lower().startswith(path) for path in PRIVATE_PATHS):
            return None, "PRIVATE_PATH"
        if not await self._allowed(url):
            return None, "ROBOTS_DISALLOWED"
        for attempt in range(self.settings.crawler.retry_attempts):
            self.images.check_failure()
            product_page = source.name == 'tiki' and source.classify(url) == 'product'
            delay_range = (self.settings.crawler.product_delay_range() if product_page else
                           (self.settings.crawler.request_delay_min_ms, self.settings.crawler.request_delay_max_ms))
            delay = random.uniform(*delay_range) / 1000
            with self.timings.measure('request_pacing'):
                await self.robots.pace(url, delay)
            try:
                with self.timings.measure('browser_goto'):
                    response = await page.goto(url, wait_until="domcontentloaded")
                self.timings.count('pages_loaded')
            except (PlaywrightTimeout, Error):
                if attempt + 1 == self.settings.crawler.retry_attempts:
                    raise CollectorPaused("NAVIGATION_FAILED: transient errors, queue saved") from None
                await self._backoff(attempt)
                continue
            if response and response.status == 429:
                self.events.emit("PAGE_RATE_LIMIT_REQUIRED", source=source.name, backoffSeconds=self.settings.crawler.retry_base_seconds * 2**attempt)
                await self._backoff(attempt)
                # Pause first; never increase traffic to evade a limit.
                raise SourceLimited("PAGE_HTTP_429")
            if source.name == "tiki" and not source.is_catalog_host(page.url):
                return None, "NON_CATALOG_REDIRECT"
            obstacle = await self._obstacle(page, source.selectors)
            if obstacle:
                with self.timings.measure('manual_wait'):
                    await wait_for_manual_action(page, source.name, source.selectors, self.settings.browser, self.events, obstacle)
                # Re-open original PUBLIC page only after successful manual action.
                continue
            if response and response.status == 403:
                self.events.emit("MANUAL_ACTION_REQUIRED", source=source.name, httpStatus=403)
                raise SourceLimited("PAGE_HTTP_403")
            if response and response.status >= 500:
                if attempt + 1 == self.settings.crawler.retry_attempts:
                    raise CollectorPaused("SOURCE_SERVER_ERROR")
                await self._backoff(attempt)
                continue
            if response and response.status >= 400:
                return None, f"HTTP_{response.status}"
            current = public_url(page.url, hosts=source.settings.product_hosts)
            if not current or any(urlsplit(current).path.lower().startswith(path) for path in PRIVATE_PATHS):
                raise CollectorPaused("NON_PUBLIC_REDIRECT: no extraction performed")
            if not await self._allowed(current):
                return None, "ROBOTS_DISALLOWED_REDIRECT"
            # Use already-rendered catalog/review payloads only when both are
            # ready. Discovery pages and incomplete products keep the fallback.
            ready = False
            if self.settings.crawler.adaptive_product_render and source.name == 'tiki' and source.classify(current) == 'product':
                from collector.sources.tiki.parsers import product_payload
                initial_content = await self._capture_content(page, attempt)
                if initial_content is None:
                    continue
                try:
                    with self.timings.measure('readiness_parse'):
                        prepared = source.prepare_html(initial_content, current)
                        payload = product_payload(prepared.soup, source.product_identity(current)[0], state=prepared.state)
                        ready = bool(payload) and (not self.settings.crawl.collect_reviews or source.review_page(initial_content, current).available)
                except ParseFailure:
                    pass
            if not ready:
                self.timings.count('render_fallback_pages')
                with self.timings.measure('render_wait_scroll'):
                    await asyncio.sleep(self.settings.crawler.render_wait_ms / 1000)
                    for _ in range(self.settings.crawler.scroll_steps):
                        await page.evaluate("window.scrollBy(0, window.innerHeight)")
                        await asyncio.sleep(0.3)
            else:
                self.timings.count('render_ready_pages')
            # Re-check after hydration/redirect, before reading any page content.
            if source.name == "tiki" and not source.is_catalog_host(page.url):
                return None, "NON_CATALOG_REDIRECT_AFTER_RENDER"
            obstacle = await self._obstacle(page, source.selectors)
            if obstacle:
                with self.timings.measure('manual_wait'):
                    await wait_for_manual_action(page, source.name, source.selectors, self.settings.browser, self.events, obstacle)
                continue
            final_url = public_url(page.url, hosts=source.settings.product_hosts)
            if not final_url or any(urlsplit(final_url).path.lower().startswith(path) for path in PRIVATE_PATHS):
                raise CollectorPaused("NON_PUBLIC_REDIRECT_AFTER_RENDER: no extraction performed")
            if not await self._allowed(final_url):
                return None, "ROBOTS_DISALLOWED_AFTER_RENDER"
            content = await self._capture_content(page, attempt)
            if content is None:
                continue
            return content, None
        raise CollectorPaused("MANUAL_RETRY_LIMIT: checkpoint saved")

    def _enqueue_review_backfill(self, source):
        added = 0
        rows = self.state.db.execute("""SELECT r.source_id,r.path,r.offset,r.length FROM records r
            LEFT JOIN review_jobs j ON j.source=r.source AND j.product_id=r.source_id
            WHERE r.source=? AND r.kind='products' AND j.product_id IS NULL
            ORDER BY r.path,r.offset""", (source,))
        for product_id, relative, offset, length in rows:
            with (self.root / relative).open('rb') as stream:
                stream.seek(offset)
                record = json.loads(stream.read(length))
            self.state.enqueue_review(source, product_id, record['sourceUrl'])
            added += 1
        self.events.emit("REVIEW_BACKFILL_QUEUED", source=source, products=added, catalogRedownload=False)

    @timed('review_collection_total', 'foreground_total')
    async def _collect_reviews(self, page, source, job, content=None):
        transient = {'REVIEW_UI_BODY_UNAVAILABLE', 'REVIEW_UI_INVALID_JSON',
                     'REVIEW_UI_TIMEOUT: checkpoint preserved',
                     'REVIEW_UI_RESPONSE_FAILED: checkpoint preserved',
                     'REVIEW_UI_PAGE_MISMATCH: checkpoint preserved',
                     'REVIEW_PAGINATION_UNAVAILABLE: review checkpoint saved',
                     'NAVIGATION_FAILED: transient errors, queue saved',
                     'CONTENT_NAVIGATION_FAILED: checkpoint preserved', 'SOURCE_SERVER_ERROR'}
        try:
            # Failed jobs are retried only after fresh work is exhausted below target.
            if job.get('retry_failures', 0):
                self.review_delay_floor_seconds = min(2, job['retry_failures'])
            await self._collect_review_pages(page, source, job, content)
        except CollectorPaused as exc:
            if hasattr(exc, 'diagnostic'):
                self.events.emit('REVIEW_RESPONSE_DIAGNOSTIC', source=source.name,
                                 productId=job['product_id'], **exc.diagnostic)
            if str(exc) not in transient:
                raise
            delay = self.state.defer_review(source.name, job['product_id'], str(exc),
                                            self.settings.crawler.review_retry_cooldown_seconds)
            self.timings.count('review_jobs_deferred')
            self.events.emit('REVIEW_RETRY_SCHEDULED', source=source.name,
                             productId=job['product_id'], reason=str(exc), cooldownSeconds=delay,
                             retryPolicy='only_after_fresh_frontier_exhausted_below_product_target')
        finally:
            self.review_delay_floor_seconds = 0

    async def _collect_review_pages(self, page, source, job, content=None):
        identity = job['product_id']
        url = job.get('next_url') or job['url']
        seen = set()
        ui_result = None
        reviews_since_checkpoint = 0
        last_persisted = None
        try:
            if content is None:
                content, reason = await self._navigate(page, url, source)
                if reason:
                    self.state.finish_review(source.name, identity, 'PARTIAL', 'UNAVAILABLE', reason)
                    return
            while True:
                with self.timings.measure('review_parse'):
                    result = ui_result if ui_result is not None else source.review_page(content, page.url)
                ui_result = None
                signature = tuple(record['sourceId'] for _, record in result.entries)
                if signature and signature in seen:
                    self.state.finish_review(source.name, identity, 'PARTIAL', 'PARTIAL', 'PAGINATION_REPEATED', result.page)
                    return
                seen.add(signature)
                for raw, record in result.entries:
                    if not self.settings.privacy.collect_reviewer_names:
                        raw['reviewerDisplayName'] = record['reviewerDisplayName'] = None
                await self._persist_review_page(source, result.entries)
                has_link = (result.next_url and source.product_identity(result.next_url)[0] == identity
                            and source.is_catalog_host(result.next_url))
                resume_url = result.next_url if has_link else job['url']
                last_persisted = (result.page, resume_url)
                reviews_since_checkpoint += len(result.entries)
                self.timings.count('review_pages_processed')
                self.timings.flush()
                if result.available and result.total == 0 or result.available and result.entries and result.page is not None and result.last_page == result.page:
                    saved = self.state.db.execute("SELECT COUNT(*) FROM records WHERE source=? AND kind='reviews' AND source_id>=? AND source_id<?",
                                                  (source.name, identity + ':', identity + ';')).fetchone()[0]
                    complete = result.total is not None and saved >= result.total
                    self.state.finish_review(source.name, identity, 'COMPLETED' if complete else 'PARTIAL',
                                             'COMPLETE' if complete else 'PARTIAL',
                                             reason=None if complete else 'REVIEW_COUNT_MISMATCH', page=result.page)
                    return
                if reviews_since_checkpoint >= self.settings.crawler.review_checkpoint_every:
                    self.state.finish_review(source.name, identity, 'PROCESSING', 'IN_PROGRESS',
                                             page=result.page, next_url=resume_url)
                    self.timings.count('review_progress_checkpoints')
                    reviews_since_checkpoint = 0
                if not has_link:
                    from collector.sources.tiki.pagination import click_review_page

                    async def before_click():
                        if not await self._allowed(page.url):
                            raise CollectorPaused('REVIEW_UI_ROBOTS_DISALLOWED')
                        self.images.check_failure()
                        delay = random.uniform(*self.settings.crawler.review_delay_range()) / 1000
                        delay = max(delay, self.review_delay_floor_seconds)
                        with self.timings.measure('request_pacing'):
                            await self.robots.pace(page.url, delay)
                        await after_click()

                    async def after_click():
                        if not source.is_catalog_host(page.url) or source.product_identity(page.url)[0] != identity:
                            raise CollectorPaused('NON_PUBLIC_REVIEW_REDIRECT')
                        obstacle = await self._obstacle(page, source.selectors)
                        if obstacle:
                            await wait_for_manual_action(page, source.name, source.selectors,
                                                         self.settings.browser, self.events, obstacle)
                            raise CollectorPaused('REVIEW_UI_MANUAL_RETRY: checkpoint preserved')

                    with self.timings.measure('review_ui_pagination'):
                        ui_result = await click_review_page(page, source, result, before_click, after_click)
                    if ui_result is not None:
                        self.timings.count('review_ui_pages')
                        continue
                    reason = 'PAGINATION_UI_UNAVAILABLE' if result.available else 'PUBLIC_REVIEW_DATA_UNAVAILABLE'
                    self.state.finish_review(source.name, identity, 'PARTIAL', 'PARTIAL' if result.available else 'UNAVAILABLE', reason, result.page)
                    self.events.emit("REVIEW_COVERAGE_PARTIAL", source=source.name, productId=identity, reason=reason, page=result.page)
                    return
                content, reason = await self._navigate(page, result.next_url, source)
                if reason:
                    raise CollectorPaused('REVIEW_PAGINATION_UNAVAILABLE: review checkpoint saved')
        except BaseException:
            # Flush the latest durable page even below the checkpoint interval.
            if last_persisted is not None:
                checkpoint_page, checkpoint_url = last_persisted
                self.state.finish_review(source.name, identity, 'PENDING', 'IN_PROGRESS',
                                         page=checkpoint_page, next_url=checkpoint_url)
            else:
                with self.state.db:
                    self.state.db.execute("UPDATE review_jobs SET status='PENDING' WHERE source=? AND product_id=?", (source.name,identity))
            raise

    async def _source(self, page, source, limit, max_pages):
        self.timings.start()
        if self.settings.crawler.background_images:
            self.images.start_worker()
        collected = 0
        visited = 0
        parse_failures = 0
        total_products = self.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='products'").fetchone()[0]
        while True:
            self.timings.flush()
            self.images.check_failure()
            if limit is not None and collected >= limit or max_pages is not None and visited >= max_pages:
                if self.settings.crawler.background_images:
                    await self.images.drain()
                self.state.set_source(source.name, "PAUSED", "test_limit")
                self.events.emit("TEST_LIMIT_REACHED", source=source.name, products=collected, pages=visited, syntheticEligible=False)
                return
            self.budget.check()
            target = self.settings.targets.get('products')
            if self.settings.crawl.stop_at_product_target and target and total_products >= target:
                if self.settings.crawler.background_images:
                    await self.images.drain()
                self.state.set_source(source.name, 'TARGET_REACHED', 'product_target_reached')
                self.events.emit('PRODUCT_TARGET_REACHED', source=source.name, products=total_products, target=target, syntheticEligible=False)
                return
            if source.name == 'tiki' and self.settings.crawl.collect_reviews:
                review_job = self.state.claim_review(source.name, include_retries=False)
                if review_job:
                    await self._collect_reviews(page, source, review_job)
                    visited += 1
                    continue
            prefer_discovery = source.name == "tiki" and visited > 0 and visited % self.settings.crawler.discovery_interval_pages == 0
            task = self.state.claim(source.name, "discovery" if prefer_discovery else None)
            if not task:
                if source.name == 'tiki':
                    retried = self.state.retry_failed_products(source.name, self.settings.crawler.retry_attempts)
                    if retried:
                        self.events.emit('FAILED_PRODUCTS_REQUEUED', source=source.name, products=retried,
                                         reason='fresh_frontier_exhausted_below_product_target')
                        continue
                    if self.settings.crawl.collect_reviews:
                        review_job = self.state.claim_review(source.name, include_retries=True,
                                                            max_retry_failures=self.settings.crawler.retry_attempts)
                        if review_job:
                            await self._collect_reviews(page, source, review_job)
                            visited += 1
                            continue
                        retry_at = self.state.next_review_retry(source.name, self.settings.crawler.retry_attempts)
                        if retry_at is not None:
                            import time
                            await asyncio.sleep(min(30, max(1, retry_at - time.time())))
                            continue
                if self.settings.crawler.background_images:
                    await self.images.drain()
                failed = self.state.db.execute("SELECT COUNT(*) FROM queue WHERE source=? AND status='FAILED'", (source.name,)).fetchone()[0]
                status = "NEEDS_PARSER_REVIEW" if failed else "DISCOVERY_DRAINED"
                self.state.set_source(source.name, status, "configured_public_frontier_drained; not all platform strategies verified")
                self.events.emit("SOURCE_FRONTIER_DRAINED", source=source.name, failedUrls=failed, syntheticEligible=False)
                return
            content = None
            try:
                identity = source.product_identity(task["url"])[0] if task["kind"] == "product" else None
                if identity and self.state.exists(source.name, "products", identity):
                    self.state.finish(task["id"], "SKIPPED", "duplicate_source_product_id")
                    continue
                content, skip_reason = await self._navigate(page, task["url"], source)
                visited += 1
                if skip_reason:
                    self.state.finish(task["id"], "SKIPPED", skip_reason)
                    continue
                # Canonical provenance reflects the public final URL, not private redirects.
                current_url = public_url(page.url, hosts=source.settings.product_hosts)
                # Save the frontier BEFORE the record: a crash after durable record
                # commit must not discard related products or pagination links.
                with self.timings.measure('discovery_parse'):
                    links = list(islice(source.discover_links(content, current_url), self.settings.crawler.max_links_per_page))
                    links.sort(key=lambda item: item[1] != "product")
                self.state.enqueue_many(source.name, [(url, kind) for url, kind in links[:self.settings.crawler.queue_batch_size] if not any(urlsplit(url).path.lower().startswith(path) for path in PRIVATE_PATHS)])
                if task["kind"] in ("product", "shop"):
                    kind = task["kind"] + "s"
                    if kind == "products":
                        identity = source.product_identity(current_url)[0]
                        with self.timings.measure('catalog_parse'):
                            records = source.fetch_catalog(content, current_url)
                        if source.name == 'tiki' and self.optimization_audits_remaining:
                            from collector.sources.tiki.equivalence import verify_snapshot
                            with self.timings.measure('optimization_parse_validation'):
                                summary = verify_snapshot(source, content, current_url, records, links,
                                    self.settings.crawler.max_links_per_page, self.settings.crawler.queue_batch_size,
                                    collect_reviews=self.settings.crawl.collect_reviews)
                            for key, value in summary.items():
                                self.timings.count('optimization_verified_' + key, value)
                            self.optimization_audits_remaining -= 1
                        if source.name == 'tiki' and self.settings.crawl.collect_reviews:
                            self.state.enqueue_review(source.name, identity, current_url)
                        # Commit the product last. If interrupted while writing
                        # its children, resume must revisit the page and finish
                        # the bundle rather than skip an already-stored product.
                        records.sort(key=lambda item: item[0] == "products")
                    else:
                        with self.timings.measure('shop_parse'):
                            raw, record = source.fetch_shop(content, current_url, task["source_id_hint"])
                        records = [(kind, raw, record)]
                    for record_kind, raw, record in records:
                        inserted = await self._persist(source, record_kind, raw, record)
                        collected += int(inserted and record_kind == "products")
                        total_products += int(inserted and record_kind == 'products')
                    if kind == 'products' and source.name == 'tiki' and self.settings.crawl.collect_reviews:
                        # Reuse the loaded page, not a second product navigation.
                        await self._collect_reviews(page, source, {'product_id':identity,'url':current_url}, content)
                    parse_failures = 0
                self.state.finish(task["id"], "COMPLETED")
            except ParseFailure:
                parse_failures += 1
                self.state.finish(task["id"], "FAILED", "public_parser_missing_required_fields")
                self.events.emit("PARSER_WARNING", source=source.name, kind=task["kind"], consecutiveFailures=parse_failures)
                if self.settings.privacy.save_parser_diagnostics and content is not None:
                    self._diagnostic(task, content, source)
                if parse_failures >= 3 and not (source.name == 'tiki' and task['kind'] == 'product'):
                    raise CollectorPaused("PARSER_REVIEW_REQUIRED: configure current public selectors before resuming")
            except CollectorPaused as exc:
                reason = str(exc).split(':', 1)[0]
                if source.name == 'tiki' and task['kind'] == 'product' and reason in {
                        'NAVIGATION_FAILED', 'CONTENT_NAVIGATION_FAILED', 'SOURCE_SERVER_ERROR'}:
                    self.state.finish(task['id'], 'FAILED', reason)
                    self.events.emit('PRODUCT_DEFERRED_WARNING', source=source.name,
                                     productId=identity, reason=reason)
                    visited += 1
                    continue
                self.state.finish(task['id'], 'PENDING', 'interrupted_or_paused')
                raise
            except BaseException:
                self.state.finish(task["id"], "PENDING", "interrupted_or_paused")
                raise

    @timed('review_page_persist_total', 'foreground_total')
    async def _persist_review_page(self, source, entries):
        from collector.sources.tiki.privacy import review_image, violations
        pending = []
        seen = set()
        for raw, record in entries:
            identity = record['sourceId']
            if identity in seen or self.state.exists(source.name, 'reviews', identity):
                continue
            seen.add(identity)
            with self.timings.measure('privacy_validation'):
                if violations(raw) or violations(record):
                    raise ParseFailure('Review privacy validation failed before image enqueue')
            pending.append((identity, raw, record))
        if not pending:
            return 0
        collect_images = self.images.enqueue if self.settings.crawler.background_images else self.images.collect
        for _, raw, record in pending:
            observed = record.get('images', [])
            urls = [url for item in observed
                    if (url := review_image(item.get('sourceUrl'), record['sourceUrl'], source.settings.image_hosts))]
            downloaded = await collect_images(source.name, urls, 'reviews', source.settings.image_hosts)
            by_url = {image['sourceUrl']: image for image in downloaded}
            record['images'] = [{**image, **by_url.get(image['sourceUrl'], {})} for image in observed]
        records = [record for _, _, record in pending]
        with self.timings.measure('review_user_ensure', 'foreground_total'):
            user_ids = self.review_users.ensure_many(source.name, records)
        for record, user_id in zip(records, user_ids):
            record['syntheticUserId'] = user_id
        with self.timings.measure('privacy_validation'):
            if any(violations(raw) or violations(record) for _, raw, record in pending):
                raise ParseFailure('Review privacy validation failed before persistence')
        estimate = sum(len(json.dumps(record, ensure_ascii=False).encode('utf-8')) + 1
                       for _, raw, normalized in pending for record in (raw, normalized))
        self.budget.check(estimate)
        inserted = self.store.append_many(source.name, 'reviews', pending)
        self.budget.account(self.store.last_written_bytes)
        self.timings.count('reviews_inserted', len(inserted))
        for identity in inserted:
            self.events.emit('RECORD_COLLECTED', source=source.name, kind='reviews', sourceId=identity, inserted=True)
        return len(inserted)

    @timed('persist_total', 'foreground_total')
    async def _persist(self, source, kind, raw, record):
        if self.state.exists(source.name, kind, record["sourceId"]):
            return False
        if source.name == 'tiki':
            from collector.sources.tiki.privacy import violations
            with self.timings.measure('privacy_validation'):
                if violations(raw) or violations(record):
                    raise ParseFailure('Catalog privacy validation failed before image enqueue')
        collect_images = self.images.enqueue if self.settings.crawler.background_images else self.images.collect
        if kind == 'reviews' and source.name == 'tiki':
            from collector.sources.tiki.privacy import review_image
            with self.timings.measure('review_user_ensure', 'foreground_total'):
                record['syntheticUserId'] = self.review_users.ensure(source.name, record)
            observed = record.get('images', [])
            urls = [url for item in observed if (url := review_image(item.get('sourceUrl'), record['sourceUrl'], source.settings.image_hosts))]
            downloaded = await collect_images(source.name, urls, 'reviews', source.settings.image_hosts)
            by_url = {image['sourceUrl']:image for image in downloaded}
            record['images'] = [{**image, **by_url.get(image['sourceUrl'], {})} for image in observed]
        elif kind in ("products", "variants"):
            observed = record["images"]
            downloaded = await collect_images(source.name, source.collect_images(record), kind, source.settings.image_hosts)
            by_url = {image["sourceUrl"]: image for image in downloaded}
            record["images"] = [{**image, **by_url.get(image["sourceUrl"], {})} for image in observed]
            if kind == "products":
                shop_url, shop_id = record.get("shopUrl"), record.get("sourceShopId")
                if shop_url and not (shop_id and self.state.exists(source.name, "shops", shop_id)):
                    self.state.enqueue(source.name, shop_url, "shop", shop_id)
                if not downloaded and not self.settings.crawler.background_images:
                    self.events.emit("PRODUCT_IMAGE_COVERAGE_WARNING", source=source.name, productId=record["sourceId"])
        elif kind == "shops":
            for field in ("avatar", "banner"):
                if record.get(field):
                    downloaded = await collect_images(source.name, [record[field]["sourceUrl"]], "shops", source.settings.image_hosts)
                    if downloaded:
                        record[field] = downloaded[0]
        if source.name == "tiki":
            from collector.sources.tiki.privacy import violations
            with self.timings.measure('privacy_validation'):
                if violations(raw) or violations(record):
                    raise ParseFailure("Catalog privacy validation failed before persistence")
        estimate = len(json.dumps(raw, ensure_ascii=False).encode()) + len(json.dumps(record, ensure_ascii=False).encode()) + 2
        self.budget.check(estimate)
        inserted = self.store.append(source.name, kind, record["sourceId"], raw, record)
        self.timings.count(kind + '_inserted', int(inserted))
        self.budget.account(self.store.last_written_bytes)
        self.events.emit("RECORD_COLLECTED", source=source.name, kind=kind, sourceId=record["sourceId"], inserted=inserted)
        return inserted

    def _diagnostic(self, task, content, source):
        from bs4 import BeautifulSoup
        from collector.sources.parsers import image_candidates
        folder = self.root / "debug" / "html"
        folder.mkdir(parents=True, exist_ok=True)
        # Never persist full rendered HTML/scripts: these can contain auth state.
        projection = f"<!doctype html><meta charset='utf-8'><h1>Public parser diagnostic</h1><p>{html_escape.escape(task['kind'])}</p><p>{html_escape.escape(task['url'])}</p><p>Required public fields missing; review selectors in browser.</p>"
        soup = BeautifulSoup(content, "html.parser")
        for node in soup.select("h1, meta[property='og:title']")[:5]:
            text = node.get("content", "") if node.name == "meta" else node.get_text(" ", strip=True)
            projection += f"<pre>{html_escape.escape(str(text)[:500])}</pre>"
        fields = source.selectors.get(task["kind"], {})
        for url in image_candidates(soup, fields.get("images", []), task["url"], source.settings.image_hosts)[:10]:
            projection += f"<p>Public image: {html_escape.escape(url)}</p>"
        (folder / f"{task['source']}_{task['id']}.html").write_text(projection, encoding="utf-8")
