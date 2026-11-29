from typing import Any, Literal

from pydantic import BaseModel, Field


class PublicRecord(BaseModel):
    source: str
    sourceId: str
    sourceUrl: str
    collectedAt: str
    dataOrigin: Literal["REAL"] = "REAL"


class Product(PublicRecord):
    sourceProductId: str
    sourceShopId: str | None = None
    name: str
    description: str | None = None
    category: dict[str, Any] | None = None
    brand: str | None = None
    price: str | None = None
    originalPrice: str | None = None
    currency: str | None = None
    rating: float | None = None
    reviewCount: int | None = None
    soldCount: int | None = None
    attributes: dict[str, Any] = Field(default_factory=dict)
    images: list[dict[str, Any]] = Field(default_factory=list)
    shopUrl: str | None = None


class Shop(PublicRecord):
    sourceShopId: str
    name: str
    description: str | None = None
    rating: float | None = None
    productCount: int | None = None
    followerCount: int | None = None
    joinedInformation: str | None = None
    avatar: dict[str, Any] | None = None
    banner: dict[str, Any] | None = None


class ImageRecord(BaseModel):
    source: str
    sourceUrl: str
    localPath: str
    sha256: str
    contentType: str
    width: int
    height: int
    fileSize: int
    collectedAt: str
    imageOrigin: Literal["REAL_SOURCE_IMAGE"] = "REAL_SOURCE_IMAGE"
