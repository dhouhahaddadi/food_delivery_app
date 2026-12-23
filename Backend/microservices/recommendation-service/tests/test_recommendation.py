from unittest.mock import AsyncMock

import mongomock
import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.models import init_db, settings
from app.services import process_event_payload, remote_clients


@pytest.fixture(autouse=True)
def mock_mongo_and_infra():
    settings.eureka_enabled = False
    settings.rabbitmq_enabled = False
    db = mongomock.MongoClient()["recommendation_test_db"]
    for col in ("interactions", "user_preferences", "recommendation_results", "dish_nutrition_cache", "processed_events"):
        db[col].delete_many({})
    init_db(custom_db=db)
    yield db


@pytest.fixture()
def client():
    with TestClient(app) as test_client:
        yield test_client


def test_health_endpoint(client):
    resp = client.get("/health")
    assert resp.status_code == 200
    assert resp.json()["status"] == "UP"


def test_preferences_crud(client):
    assert client.get("/preferences/42").status_code == 404
    put_resp = client.put(
        "/preferences/42",
        json={"preferredCategories": ["Tunisien"], "excludedAllergens": ["gluten"], "maxCalories": 650},
    )
    assert put_resp.status_code == 200
    assert put_resp.json()["excludedAllergens"] == ["GLUTEN"]
    assert client.get("/preferences/42").status_code == 200


def test_interactions_and_ml_recommendations(client, monkeypatch):
    sample_dishes = [
        {"id": 1, "restaurantId": 10, "name": "Couscous Royal", "category": "Tunisien", "price": 18.0, "available": True},
        {"id": 2, "restaurantId": 10, "name": "Couscous Poulet", "category": "Tunisien", "price": 15.0, "available": True},
        {"id": 3, "restaurantId": 10, "name": "Pizza 4 Fromages", "category": "Italien", "price": 14.0, "available": True},
    ]
    monkeypatch.setattr(remote_clients, "fetch_available_dishes", AsyncMock(return_value=(sample_dishes, False)))

    client.put("/preferences/7", json={"preferredCategories": ["Tunisien"], "excludedAllergens": ["MILK"], "maxCalories": 700})
    assert client.post(
        "/interactions",
        json={"userId": 7, "itemType": "DISH", "itemId": 1, "action": "ORDER", "category": "Tunisien", "restaurantId": 10},
    ).status_code == 201

    assert process_event_payload({
        "eventId": "evt-nutri-1", "eventType": "NutritionInfoUpdated",
        "payload": {"dishId": 3, "restaurantId": 10, "caloriesKcal": 850, "allergens": ["MILK"]},
    }) is True
    assert process_event_payload({"eventId": "evt-nutri-1", "eventType": "NutritionInfoUpdated", "payload": {}}) is False

    rec = client.get("/recommendations/users/7")
    assert rec.status_code == 200
    body = rec.json()
    assert body["strategy"] == "HYBRID_ML"
    dish_ids = [item["dishId"] for item in body["items"]]
    assert 3 not in dish_ids and 1 in dish_ids and 2 in dish_ids


def test_graceful_degradation_and_dish_deleted(client, monkeypatch):
    monkeypatch.setattr(remote_clients, "fetch_available_dishes", AsyncMock(return_value=([], True)))
    process_event_payload({"eventId": "evt-nutri-2", "eventType": "NutritionInfoUpdated", "payload": {"dishId": 99, "caloriesKcal": 450}})
    rec = client.get("/recommendations/users/12").json()
    assert rec["degraded"] is True
    assert [i["dishId"] for i in rec["items"]] == [99]

    assert process_event_payload({"eventId": "evt-del-99", "eventType": "DishDeleted", "payload": {"dishId": 99}}) is True


def test_order_paid_ignored_to_avoid_double_counting(mock_mongo_and_infra):
    # OrderPaid ne doit pas créer d'interaction (seul OrderItemPurchased est traité)
    assert process_event_payload({
        "eventId": "evt-paid-1", "eventType": "OrderPaid",
        "payload": {"userId": 5, "restaurantId": 10, "items": [{"dishId": 1, "quantity": 1}]},
    }) is True
    assert mock_mongo_and_infra.interactions.count_documents({"user_id": 5}) == 0

    assert process_event_payload({
        "eventId": "evt-purchased-1", "eventType": "OrderItemPurchased",
        "payload": {"userId": 5, "restaurantId": 10, "items": [{"dishId": 1, "quantity": 1}]},
    }) is True
    assert mock_mongo_and_infra.interactions.count_documents({"user_id": 5}) == 1
