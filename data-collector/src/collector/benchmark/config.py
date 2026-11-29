from datetime import datetime
from pathlib import Path

import yaml
from pydantic import BaseModel, ConfigDict, Field, model_validator


class BenchmarkSettings(BaseModel):
    model_config = ConfigDict(extra="forbid")
    catalog_dataset: Path = Path("dataset/tiki-public")
    output_dir: Path = Path("dataset/performance")
    seed: int = 42
    reference_time: datetime = datetime(2026, 10, 1, 12)
    users: int = Field(100000, ge=1)
    orders: int = Field(1000000, ge=1)
    order_items: int = Field(4000000, ge=1)
    carts: int = Field(100000, ge=1)
    cart_items: int = Field(500000, ge=1)
    wishlists: int = Field(500000, ge=0)
    follows: int = Field(500000, ge=0)
    reviews: int = Field(500000, ge=0)
    target_products: int = Field(200000, ge=1)
    target_variants: int = Field(600000, ge=1)
    target_shops: int = Field(10000, ge=1)
    records_per_file: int = Field(20000, ge=1)
    batch_records: int = Field(10000, ge=1)
    max_disk_gb: float = Field(25, gt=0)
    min_free_gb: float = Field(20, ge=0)

    @model_validator(mode="after")
    def coherent(self):
        if self.order_items < self.orders:
            raise ValueError("Each order needs at least one order item")
        if self.carts > self.users:
            raise ValueError("At most one cart per user")
        if self.reviews > self.order_items:
            raise ValueError("At most one review per order item")
        if self.reference_time.tzinfo is not None:
            raise ValueError("reference_time must be a local date/time for JPA LocalDateTime")
        return self


def load_benchmark_settings(path):
    path = Path(path).resolve()
    settings = BenchmarkSettings.model_validate(yaml.safe_load(path.read_text(encoding="utf-8")))
    root = path.parent.parent
    for field in ("catalog_dataset", "output_dir"):
        value = getattr(settings, field)
        setattr(settings, field, value.resolve() if value.is_absolute() else (root / value).resolve())
    if settings.catalog_dataset == settings.output_dir or settings.catalog_dataset in settings.output_dir.parents or settings.output_dir in settings.catalog_dataset.parents:
        raise ValueError("Benchmark output and live catalog must be separate directories")
    return settings
