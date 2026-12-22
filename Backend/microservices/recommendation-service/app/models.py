from __future__ import annotations

import logging
from datetime import datetime, timezone
from enum import Enum
from typing import List, Optional
from pydantic import BaseModel, ConfigDict, Field
from pydantic_settings import BaseSettings, SettingsConfigDict
from pymongo import ASCENDING, DESCENDING, MongoClient
from pymongo.database import Database

logger = logging.getLogger(__name__)


# ---- Configuration ----

class Settings(BaseSettings):
    """Configuration centralisée du microservice Recommendation (YummyGo)."""

    app_name: str = "recommendation-service"
    app_title: str = "YummyGo - Recommendation Service"
    app_version: str = "1.0.0"
    host: str = "0.0.0.0"
    port: int = 8087

    mongodb_uri: str = "mongodb://localhost:27017"
    mongodb_db: str = "recommendation_db"
    recommendation_ttl_seconds: int = 3600

    eureka_enabled: bool = True
    eureka_server_url: str = "http://localhost:8761/eureka"
    eureka_instance_host: str = "localhost"
    eureka_heartbeat_seconds: int = 30

    restaurant_service_url: str = "http://localhost:8081"
    smart_nutrition_service_url: str = "http://localhost:8085"
    http_connect_timeout: float = 2.0
    http_read_timeout: float = 3.0

    rabbitmq_enabled: bool = True
    rabbitmq_url: str = "amqp://guest:guest@localhost:5672/"
    rabbitmq_exchange: str = "yummygo.events"

    model_config = SettingsConfigDict(env_prefix="RECOMMENDATION_", env_file=".env", extra="ignore")


settings = Settings()


# ---- Base MongoDB ----

_client: Optional[MongoClient] = None
_db: Optional[Database] = None


def init_db(custom_db: Optional[Database] = None) -> Database:
    global _client, _db
    if custom_db is not None:
        _db = custom_db
    elif _db is not None:
        return _db
    else:
        _client = MongoClient(settings.mongodb_uri, serverSelectionTimeoutMS=3000)
        _db = _client[settings.mongodb_db]
    try:
        _db.interactions.create_index([("user_id", ASCENDING), ("timestamp", DESCENDING)])
        _db.interactions.create_index([("item_id", ASCENDING), ("item_type", ASCENDING)])
        _db.user_preferences.create_index([("user_id", ASCENDING)], unique=True)
        _db.recommendation_results.create_index([("user_id", ASCENDING), ("generated_at", DESCENDING)])
        _db.recommendation_results.create_index(
            [("generated_at", ASCENDING)], expireAfterSeconds=settings.recommendation_ttl_seconds
        )
        _db.dish_nutrition_cache.create_index([("dish_id", ASCENDING)], unique=True)
        _db.processed_events.create_index([("event_id", ASCENDING)], unique=True)
    except Exception as exc:
        logger.warning("Impossible de créer certains index MongoDB : %s", exc)
    return _db


def get_db() -> Database:
    return _db if _db is not None else init_db()


def close_db() -> None:
    global _client, _db
    if _client is not None:
        _client.close()
        _client = None
    _db = None


def ping_db() -> bool:
    try:
        get_db().command("ping")
        return True
    except Exception:
        return False


# ---- Schémas REST (Pydantic) ----

class ItemType(str, Enum):
    DISH = "DISH"
    RESTAURANT = "RESTAURANT"
    CATEGORY = "CATEGORY"


class InteractionAction(str, Enum):
    VIEW = "VIEW"
    FAVORITE = "FAVORITE"
    ORDER = "ORDER"


class InteractionRequest(BaseModel):
    userId: int = Field(..., gt=0)
    itemType: ItemType
    itemId: int = Field(..., gt=0)
    action: InteractionAction
    category: Optional[str] = Field(default=None, max_length=80)
    restaurantId: Optional[int] = Field(default=None, gt=0)


class InteractionResponse(BaseModel):
    id: str
    userId: int
    itemType: ItemType
    itemId: int
    action: InteractionAction
    category: Optional[str] = None
    restaurantId: Optional[int] = None
    timestamp: datetime


class PreferenceRequest(BaseModel):
    preferredCategories: List[str] = Field(default_factory=list)
    excludedAllergens: List[str] = Field(default_factory=list)
    maxCalories: Optional[int] = Field(default=None, ge=0)
    dietType: Optional[str] = Field(default=None, max_length=40)


class PreferenceResponse(BaseModel):
    userId: int
    preferredCategories: List[str] = Field(default_factory=list)
    excludedAllergens: List[str] = Field(default_factory=list)
    maxCalories: Optional[int] = None
    dietType: Optional[str] = None
    updatedAt: datetime


class RecommendedItem(BaseModel):
    dishId: int
    restaurantId: Optional[int] = None
    name: Optional[str] = None
    category: Optional[str] = None
    price: Optional[float] = None
    score: float = Field(..., ge=0.0, le=1.0)
    reason: str
    caloriesKcal: Optional[int] = None
    allergens: List[str] = Field(default_factory=list)
    available: bool = True


class RecommendationResponse(BaseModel):
    userId: int
    items: List[RecommendedItem]
    strategy: str
    degraded: bool = False
    generatedAt: datetime


class HealthResponse(BaseModel):
    status: str
    service: str
    database: str
    timestamp: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))
    model_config = ConfigDict(from_attributes=True)
