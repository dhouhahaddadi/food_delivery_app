from __future__ import annotations

import logging
from contextlib import asynccontextmanager
from datetime import datetime, timezone
from typing import List, Optional

from fastapi import FastAPI, HTTPException, Query, status
from fastapi.openapi.utils import get_openapi

from app.models import (
    HealthResponse,
    InteractionRequest,
    InteractionResponse,
    PreferenceRequest,
    PreferenceResponse,
    RecommendationResponse,
    close_db,
    get_db,
    init_db,
    ping_db,
    settings,
)
from app.services import eureka_client, rabbitmq_consumer, recommendation_engine

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s [%(name)s] %(message)s")


@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()
    await eureka_client.start_heartbeat()
    await rabbitmq_consumer.start()
    yield
    await rabbitmq_consumer.stop()
    await eureka_client.deregister()
    close_db()


app = FastAPI(
    title=settings.app_title,
    version=settings.app_version,
    description="Microservice de recommandation personnalisée de plats (FastAPI, Scikit-learn, MongoDB) pour YummyGo.",
    openapi_url="/v3/api-docs",
    docs_url="/swagger-ui.html",
    lifespan=lifespan,
)


def custom_openapi():
    if app.openapi_schema:
        return app.openapi_schema
    schema = get_openapi(title=app.title, version=app.version, description=app.description, routes=app.routes)
    schema.setdefault("components", {}).setdefault("securitySchemes", {})["bearerAuth"] = {
        "type": "http", "scheme": "bearer", "bearerFormat": "JWT"
    }
    schema["security"] = [{"bearerAuth": []}]
    app.openapi_schema = schema
    return schema


app.openapi = custom_openapi


@app.get("/health", response_model=HealthResponse, tags=["Health"])
def health() -> HealthResponse:
    db_ok = ping_db()
    return HealthResponse(status="UP" if db_ok else "DEGRADED", service=settings.app_name, database="UP" if db_ok else "DOWN")


@app.get("/recommendations/users/{user_id}", response_model=RecommendationResponse, tags=["Recommendations"])
async def get_recommendations(
    user_id: int,
    restaurantId: Optional[int] = Query(default=None, gt=0),
    limit: int = Query(default=10, ge=1, le=50),
    maxCalories: Optional[int] = Query(default=None, ge=0),
    excludeAllergens: Optional[str] = Query(default=None),
) -> RecommendationResponse:
    if user_id <= 0:
        raise HTTPException(status_code=400, detail="userId doit être positif")
    allergens = [a.strip().upper() for a in excludeAllergens.split(",") if a.strip()] if excludeAllergens else None
    return await recommendation_engine.recommend(
        user_id=user_id, restaurant_id=restaurantId, limit=limit, max_calories=maxCalories, exclude_allergens=allergens
    )


@app.post("/interactions", response_model=InteractionResponse, status_code=status.HTTP_201_CREATED, tags=["Interactions"])
def record_interaction(request: InteractionRequest) -> InteractionResponse:
    now = datetime.now(timezone.utc)
    doc = {
        "user_id": request.userId, "item_type": request.itemType.value, "item_id": request.itemId,
        "action": request.action.value, "category": request.category, "restaurant_id": request.restaurantId, "timestamp": now,
    }
    res = get_db().interactions.insert_one(doc)
    return InteractionResponse(id=str(res.inserted_id), timestamp=now, **request.model_dump())


@app.get("/interactions/users/{user_id}", response_model=List[InteractionResponse], tags=["Interactions"])
def list_interactions(user_id: int, limit: int = Query(default=50, ge=1, le=200)) -> List[InteractionResponse]:
    if user_id <= 0:
        raise HTTPException(status_code=400, detail="userId doit être positif")
    cursor = get_db().interactions.find({"user_id": user_id}).sort("timestamp", -1).limit(limit)
    return [
        InteractionResponse(
            id=str(d["_id"]), userId=d["user_id"], itemType=d["item_type"], itemId=d["item_id"],
            action=d["action"], category=d.get("category"), restaurantId=d.get("restaurant_id"), timestamp=d["timestamp"],
        )
        for d in cursor
    ]


@app.get("/preferences/{user_id}", response_model=PreferenceResponse, tags=["Preferences"])
def get_preferences(user_id: int) -> PreferenceResponse:
    if user_id <= 0:
        raise HTTPException(status_code=400, detail="userId doit être positif")
    doc = get_db().user_preferences.find_one({"user_id": user_id})
    if not doc:
        raise HTTPException(status_code=404, detail=f"Préférences introuvables pour l'utilisateur {user_id}")
    return PreferenceResponse(
        userId=doc["user_id"], preferredCategories=doc.get("preferred_categories", []),
        excludedAllergens=doc.get("excluded_allergens", []), maxCalories=doc.get("max_calories"),
        dietType=doc.get("diet_type"), updatedAt=doc["updated_at"],
    )


@app.put("/preferences/{user_id}", response_model=PreferenceResponse, tags=["Preferences"])
def upsert_preferences(user_id: int, request: PreferenceRequest) -> PreferenceResponse:
    if user_id <= 0:
        raise HTTPException(status_code=400, detail="userId doit être positif")
    now = datetime.now(timezone.utc)
    categories = [c.strip() for c in request.preferredCategories if c.strip()]
    allergens = [a.strip().upper() for a in request.excludedAllergens if a.strip()]
    get_db().user_preferences.update_one(
        {"user_id": user_id},
        {"$set": {
            "user_id": user_id, "preferred_categories": categories, "excluded_allergens": allergens,
            "max_calories": request.maxCalories, "diet_type": request.dietType, "updated_at": now,
        }},
        upsert=True,
    )
    return PreferenceResponse(
        userId=user_id, preferredCategories=categories, excludedAllergens=allergens,
        maxCalories=request.maxCalories, dietType=request.dietType, updatedAt=now,
    )


if __name__ == "__main__":
    import uvicorn

    uvicorn.run("app.main:app", host=settings.host, port=settings.port, reload=True)
