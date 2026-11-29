from pathlib import Path
from typing import Literal

import yaml
from pydantic import BaseModel, ConfigDict, Field, model_validator


class StrictModel(BaseModel):
    model_config = ConfigDict(extra="forbid")


class BrowserSettings(StrictModel):
    channel: Literal["chrome"] = "chrome"
    user_data_dir: Path = Path(".chrome-crawler-profile")
    profile_directory: str = "Default"
    headless: bool = False
    navigation_timeout_ms: int = Field(45000, gt=0)
    manual_action_timeout_seconds: int = Field(600, gt=0)
    poll_seconds: float = Field(3, gt=0)

    @model_validator(mode="after")
    def safe_directory(self):
        if not self.profile_directory or Path(self.profile_directory).name != self.profile_directory:
            raise ValueError("profile_directory must be a directory name, not a path")
        return self


class CrawlerSettings(StrictModel):
    page_concurrency: Literal[1] = 1
    image_concurrency: int = Field(6, ge=1, le=16)
    background_images: bool = False
    image_queue_max_pending: int = Field(2000, ge=1)
    image_queue_blocking: bool = True
    image_retry_attempts: int = Field(1, ge=1, le=3)
    image_max_attempts: int = Field(3, ge=1, le=10)
    image_retry_cooldown_seconds: float = Field(600, ge=10)
    adaptive_product_render: bool = False
    collect_timings: bool = False
    timing_flush_seconds: float = Field(60, ge=10)
    verify_optimization_pages: int = Field(0, ge=0, le=1000)
    request_delay_min_ms: int = Field(1000, ge=0)
    request_delay_max_ms: int = Field(3000, ge=0)
    product_delay_min_ms: int | None = Field(None, ge=0)
    product_delay_max_ms: int | None = Field(None, ge=0)
    review_delay_min_ms: int | None = Field(None, ge=0)
    review_delay_max_ms: int | None = Field(None, ge=0)
    review_checkpoint_every: int = Field(50, ge=1, le=1000)
    review_retry_cooldown_seconds: float = Field(600, ge=60)
    retry_attempts: int = Field(3, ge=1)
    retry_base_seconds: float = Field(5, gt=0)
    render_wait_ms: int = Field(1500, ge=0)
    scroll_steps: int = Field(2, ge=0, le=20)
    queue_batch_size: int = Field(500, ge=1)
    max_links_per_page: int = Field(500, ge=1)
    discovery_interval_pages: int = Field(20, ge=1)
    respect_robots: Literal[True] = True
    robots_failure: Literal["pause"] = "pause"

    @model_validator(mode="after")
    def delay_range(self):
        if self.request_delay_max_ms < self.request_delay_min_ms:
            raise ValueError("maximum request delay must be >= minimum delay")
        low, high = self.product_delay_range()
        if high < low:
            raise ValueError('maximum product delay must be >= minimum delay')
        low, high = self.review_delay_range()
        if high < low:
            raise ValueError('maximum review delay must be >= minimum delay')
        return self

    def product_delay_range(self):
        return (self.request_delay_min_ms if self.product_delay_min_ms is None else self.product_delay_min_ms,
                self.request_delay_max_ms if self.product_delay_max_ms is None else self.product_delay_max_ms)

    def review_delay_range(self):
        return (self.request_delay_min_ms if self.review_delay_min_ms is None else self.review_delay_min_ms,
                self.request_delay_max_ms if self.review_delay_max_ms is None else self.review_delay_max_ms)


class CrawlSettings(StrictModel):
    prefer_real_data: Literal[True] = True
    stop_when_sources_exhausted: Literal[True] = True
    source_priority: list[str] = Field(default_factory=lambda: ["shopee", "lazada", "tiki"])
    auto_generate_synthetic: Literal[False] = False
    stop_at_product_target: bool = False
    collect_reviews: bool = False
    backfill_existing_reviews: bool = False


class StorageSettings(StrictModel):
    dataset_dir: Path = Path("dataset")
    max_disk_gb: float = Field(200, gt=0)
    min_free_gb: float = Field(2, ge=0)
    records_per_file: int = Field(20000, gt=0)
    max_file_mb: float = Field(64, gt=0)
    max_image_mb: float = Field(25, gt=0)
    image_timeout_seconds: float = Field(30, gt=0)


class PrivacySettings(StrictModel):
    collect_own_account: Literal[False] = False
    collect_reviewer_names: bool = False
    save_parser_diagnostics: bool = True


class SourceSettings(StrictModel):
    base_url: str
    product_hosts: list[str]
    image_hosts: list[str]
    seed_urls: list[str] = Field(default_factory=list)
    search_keywords: list[str] = Field(default_factory=list)
    search_template: str = "/search?q={keyword}"


class Settings(StrictModel):
    browser: BrowserSettings = Field(default_factory=BrowserSettings)
    crawler: CrawlerSettings = Field(default_factory=CrawlerSettings)
    crawl: CrawlSettings = Field(default_factory=CrawlSettings)
    storage: StorageSettings = Field(default_factory=StorageSettings)
    privacy: PrivacySettings = Field(default_factory=PrivacySettings)
    synthetic: dict[str, int] = Field(default_factory=lambda: {"seed": 42})
    targets: dict[str, int] = Field(default_factory=dict)
    sources: dict[str, SourceSettings] = Field(default_factory=dict)


def load_settings(path: Path) -> Settings:
    path = path.resolve()
    settings = Settings.model_validate(yaml.safe_load(path.read_text(encoding="utf-8")))
    root = path.parent.parent
    for obj, attr in [(settings.browser, "user_data_dir"), (settings.storage, "dataset_dir")]:
        value = getattr(obj, attr).expanduser()
        setattr(obj, attr, value.resolve() if value.is_absolute() else (root / value).resolve())
    profile = settings.browser.user_data_dir
    dataset = settings.storage.dataset_dir
    if profile == dataset or dataset in profile.parents or profile in dataset.parents:
        raise ValueError("Chrome profile and dataset must be separate directories")
    return settings
