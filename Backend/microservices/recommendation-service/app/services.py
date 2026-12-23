from __future__ import annotations

import asyncio
import json
import logging
import socket
from datetime import datetime, timezone
from typing import Any, Dict, List, Optional, Set, Tuple

import aio_pika
import httpx
import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity

from app.models import RecommendedItem, RecommendationResponse, get_db, settings

logger = logging.getLogger(__name__)

ACTION_WEIGHTS = {"ORDER": 3.0, "FAVORITE": 2.0, "VIEW": 1.0}


# ---- 1. Eureka ----

class EurekaClient:
    def __init__(self) -> None:
        self._task: Optional[asyncio.Task] = None
        self._running = False
        self._instance_id = f"{settings.eureka_instance_host}:{settings.app_name}:{settings.port}"

    @property
    def _app_url(self) -> str:
        return f"{settings.eureka_server_url.rstrip('/')}/apps/{settings.app_name.upper()}"

    async def register(self) -> None:
        if not settings.eureka_enabled:
            return
        ip_addr = "127.0.0.1"
        try:
            ip_addr = socket.gethostbyname(socket.gethostname())
        except Exception:
            pass
        payload = {
            "instance": {
                "instanceId": self._instance_id,
                "hostName": settings.eureka_instance_host,
                "app": settings.app_name.upper(),
                "ipAddr": ip_addr,
                "status": "UP",
                "port": {"$": settings.port, "@enabled": "true"},
                "homePageUrl": f"http://{settings.eureka_instance_host}:{settings.port}/",
                "statusPageUrl": f"http://{settings.eureka_instance_host}:{settings.port}/health",
                "healthCheckUrl": f"http://{settings.eureka_instance_host}:{settings.port}/health",
                "vipAddress": settings.app_name,
                "dataCenterInfo": {
                    "@class": "com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo",
                    "name": "MyOwn",
                },
            }
        }
        try:
            async with httpx.AsyncClient(timeout=3.0) as client:
                await client.post(self._app_url, json=payload)
        except Exception as exc:
            logger.warning("Eureka indisponible au démarrage (%s) — mode autonome.", exc)

    async def start_heartbeat(self) -> None:
        if not settings.eureka_enabled:
            return
        await self.register()
        self._running = True
        self._task = asyncio.create_task(self._heartbeat_loop())

    async def _heartbeat_loop(self) -> None:
        while self._running:
            await asyncio.sleep(settings.eureka_heartbeat_seconds)
            try:
                async with httpx.AsyncClient(timeout=3.0) as client:
                    resp = await client.put(f"{self._app_url}/{self._instance_id}")
                    if resp.status_code == 404:
                        await self.register()
            except Exception:
                pass

    async def deregister(self) -> None:
        self._running = False
        if self._task:
            self._task.cancel()
        if settings.eureka_enabled:
            try:
                async with httpx.AsyncClient(timeout=2.0) as client:
                    await client.delete(f"{self._app_url}/{self._instance_id}")
            except Exception:
                pass

    async def resolve_service_url(self, service_name: str, fallback_url: str) -> str:
        if not settings.eureka_enabled:
            return fallback_url
        try:
            url = f"{settings.eureka_server_url.rstrip('/')}/apps/{service_name.upper()}"
            async with httpx.AsyncClient(timeout=2.0) as client:
                resp = await client.get(url, headers={"Accept": "application/json"})
                if resp.status_code == 200:
                    instances = resp.json().get("application", {}).get("instance", [])
                    if isinstance(instances, dict):
                        instances = [instances]
                    for inst in instances:
                        if inst.get("status") == "UP":
                            host = inst.get("hostName") or inst.get("ipAddr")
                            port = inst.get("port", {}).get("$")
                            if host and port:
                                return f"http://{host}:{port}"
        except Exception:
            pass
        return fallback_url


eureka_client = EurekaClient()


# ---- 2. Appels synchrones REST (Restaurant & Smart Nutrition) ----

class RemoteServiceClients:
    def _timeout(self) -> httpx.Timeout:
        return httpx.Timeout(connect=settings.http_connect_timeout, read=settings.http_read_timeout, write=2.0, pool=2.0)

    async def fetch_available_dishes(self, restaurant_id: Optional[int] = None) -> Tuple[List[Dict[str, Any]], bool]:
        base_url = await eureka_client.resolve_service_url("restaurant-service", settings.restaurant_service_url)
        dishes: List[Dict[str, Any]] = []
        try:
            async with httpx.AsyncClient(base_url=base_url, timeout=self._timeout()) as client:
                if restaurant_id is not None:
                    dishes = await self._fetch_menu(client, restaurant_id)
                else:
                    resp = await client.get("/api/restaurants")
                    if resp.status_code != 200:
                        return [], True
                    for r in resp.json()[:10]:
                        if r.get("id") is not None:
                            dishes.extend(await self._fetch_menu(client, r["id"]))
            return [d for d in dishes if d.get("available", True)], False
        except Exception as exc:
            logger.warning("restaurant-service indisponible (%s) — dégradation gracieuse.", exc)
            return [], True

    async def _fetch_menu(self, client: httpx.AsyncClient, restaurant_id: int) -> List[Dict[str, Any]]:
        resp = await client.get(f"/api/restaurants/{restaurant_id}/menu")
        if resp.status_code != 200:
            return []
        data = resp.json()
        menus = data if isinstance(data, list) else (data.get("menus") or [data])
        collected: List[Dict[str, Any]] = []
        for menu in menus:
            for category in menu.get("categories", []):
                cat_name = category.get("name", "")
                for dish in category.get("dishes", []):
                    d = dict(dish)
                    d.setdefault("restaurantId", restaurant_id)
                    d.setdefault("category", cat_name)
                    collected.append(d)
        return collected

    async def fetch_nutrition_dishes(
        self, max_calories: Optional[int] = None, exclude_allergens: Optional[List[str]] = None
    ) -> Tuple[Optional[Dict[int, Dict[str, Any]]], bool]:
        base_url = await eureka_client.resolve_service_url("smart-nutrition-service", settings.smart_nutrition_service_url)
        params: Dict[str, Any] = {}
        if max_calories is not None:
            params["maxCalories"] = max_calories
        if exclude_allergens:
            params["excludeAllergens"] = ",".join(exclude_allergens)
        try:
            async with httpx.AsyncClient(base_url=base_url, timeout=self._timeout()) as client:
                resp = await client.get("/nutrition/dishes", params=params)
                if resp.status_code != 200:
                    return None, True
                return {int(item["dishId"]): item for item in resp.json() if "dishId" in item}, False
        except Exception:
            return None, True


remote_clients = RemoteServiceClients()


# ---- 3. Messagerie asynchrone RabbitMQ (idempotente) ----

def process_event_payload(event: Dict[str, Any]) -> bool:
    db = get_db()
    event_id = event.get("eventId")
    if event_id:
        if db.processed_events.find_one({"event_id": event_id}):
            return False
        db.processed_events.insert_one({"event_id": event_id, "processed_at": datetime.now(timezone.utc)})

    event_type = event.get("eventType", "")
    payload = event.get("payload") or {}
    now = datetime.now(timezone.utc)

    if event_type == "OrderItemPurchased":
        user_id = payload.get("userId")
        items = payload.get("items") or payload.get("plats") or []
        if not items and payload.get("dishId") is not None:
            items = [{"dishId": payload.get("dishId"), "category": payload.get("category")}]
        if user_id is not None:
            for item in items:
                if item.get("dishId") is not None:
                    db.interactions.insert_one(
                        {
                            "user_id": int(user_id),
                            "item_type": "DISH",
                            "item_id": int(item["dishId"]),
                            "action": "ORDER",
                            "category": item.get("category"),
                            "restaurant_id": payload.get("restaurantId"),
                            "timestamp": now,
                        }
                    )
                    if item.get("category"):
                        db.user_preferences.update_one(
                            {"user_id": int(user_id)},
                            {"$addToSet": {"preferred_categories": item["category"]}, "$set": {"updated_at": now}},
                            upsert=True,
                        )
        return True

    if event_type == "NutritionInfoUpdated" and payload.get("dishId") is not None:
        did = int(payload["dishId"])
        db.dish_nutrition_cache.update_one(
            {"dish_id": did},
            {
                "$set": {
                    "dish_id": did,
                    "restaurant_id": payload.get("restaurantId"),
                    "calories_kcal": payload.get("caloriesKcal"),
                    "allergens": [str(a).upper() for a in payload.get("allergens", [])],
                    "verification_status": payload.get("verificationStatus", "UNVERIFIED"),
                    "updated_at": now,
                }
            },
            upsert=True,
        )
        return True

    if event_type == "DishDeleted" and payload.get("dishId") is not None:
        db.dish_nutrition_cache.delete_one({"dish_id": int(payload["dishId"])})
        return True

    return True


class RabbitMQConsumer:
    def __init__(self) -> None:
        self._task: Optional[asyncio.Task] = None
        self._connection: Optional[aio_pika.RobustConnection] = None

    async def start(self) -> None:
        if settings.rabbitmq_enabled:
            self._task = asyncio.create_task(self._consume_loop())

    async def _consume_loop(self) -> None:
        while True:
            try:
                self._connection = await aio_pika.connect_robust(settings.rabbitmq_url, timeout=5)
                channel = await self._connection.channel()
                exchange = await channel.declare_exchange(settings.rabbitmq_exchange, aio_pika.ExchangeType.TOPIC, durable=True)
                dlx = await channel.declare_exchange(f"{settings.rabbitmq_exchange}.dlx", aio_pika.ExchangeType.DIRECT, durable=True)
                dlq = await channel.declare_queue("recommendation.events.dlq", durable=True)
                await dlq.bind(dlx, routing_key="recommendation.events.dlq")
                queue = await channel.declare_queue(
                    "recommendation.events",
                    durable=True,
                    arguments={
                        "x-dead-letter-exchange": f"{settings.rabbitmq_exchange}.dlx",
                        "x-dead-letter-routing-key": "recommendation.events.dlq",
                    },
                )
                for key in ("order.item.purchased", "nutrition.info.updated", "restaurant.dish.deleted"):
                    await queue.bind(exchange, routing_key=key)
                logger.info("Connecté à RabbitMQ — écoute de la queue recommendation.events")
                async with queue.iterator() as queue_iter:
                    async for message in queue_iter:
                        async with message.process(requeue=False):
                            payload = json.loads(message.body.decode("utf-8"))
                            processed = process_event_payload(payload)
                            logger.info(
                                "Événement RabbitMQ %s (%s) — traité=%s",
                                payload.get("eventType"),
                                payload.get("eventId"),
                                processed,
                            )
            except asyncio.CancelledError:
                raise
            except Exception as exc:
                logger.warning("RabbitMQ indisponible (%s) — nouvelle tentative dans 5s.", exc)
                await asyncio.sleep(5)

    async def stop(self) -> None:
        if self._task:
            self._task.cancel()
        if self._connection and not self._connection.is_closed:
            await self._connection.close()


rabbitmq_consumer = RabbitMQConsumer()


# ---- 4. Moteur IA simple (Scikit-learn TF-IDF + Règles) ----

class RecommendationEngine:
    async def recommend(
        self,
        user_id: int,
        restaurant_id: Optional[int] = None,
        limit: int = 10,
        max_calories: Optional[int] = None,
        exclude_allergens: Optional[List[str]] = None,
    ) -> RecommendationResponse:
        db = get_db()
        pref = db.user_preferences.find_one({"user_id": user_id}) or {}
        preferred_categories: Set[str] = {c.strip().lower() for c in pref.get("preferred_categories", []) if c}
        effective_max_cal = max_calories if max_calories is not None else pref.get("max_calories")
        effective_excluded: Set[str] = {
            a.strip().upper()
            for a in (exclude_allergens if exclude_allergens is not None else pref.get("excluded_allergens", []))
            if a
        }

        dishes, rest_degraded = await remote_clients.fetch_available_dishes(restaurant_id=restaurant_id)
        if not dishes and rest_degraded:
            dishes = [
                {"id": int(d["dish_id"]), "restaurantId": d.get("restaurant_id"), "name": f"Plat #{d['dish_id']}", "category": "", "available": True}
                for d in db.dish_nutrition_cache.find({})
                if "dish_id" in d
            ]

        nutrition_cache = {int(doc["dish_id"]): doc for doc in db.dish_nutrition_cache.find({})}
        nutri_degraded = False
        if not nutrition_cache and (effective_max_cal is not None or effective_excluded):
            remote_nutri, nutri_degraded = await remote_clients.fetch_nutrition_dishes(
                max_calories=effective_max_cal,
                exclude_allergens=list(effective_excluded) if effective_excluded else None,
            )
            if remote_nutri:
                for did, info in remote_nutri.items():
                    nutrition_cache[did] = {
                        "dish_id": did,
                        "calories_kcal": info.get("caloriesKcal"),
                        "allergens": [a.get("code", "").upper() for a in info.get("allergens", [])],
                    }

        filtered_dishes = []
        for dish in dishes:
            nutri = nutrition_cache.get(int(dish["id"]))
            if nutri:
                cal = nutri.get("calories_kcal")
                dish_allergens = {a.upper() for a in nutri.get("allergens", [])}
                if effective_max_cal is not None and cal is not None and cal > effective_max_cal:
                    continue
                if effective_excluded and dish_allergens.intersection(effective_excluded):
                    continue
            filtered_dishes.append(dish)

        if not filtered_dishes:
            return RecommendationResponse(
                userId=user_id, items=[], strategy="COLD_START",
                degraded=rest_degraded or nutri_degraded, generatedAt=datetime.now(timezone.utc),
            )

        user_interactions = list(db.interactions.find({"user_id": user_id}))
        all_interactions = list(db.interactions.find({"item_type": "DISH"}))

        popularity: Dict[int, float] = {}
        for inter in all_interactions:
            iid = int(inter["item_id"])
            popularity[iid] = popularity.get(iid, 0.0) + ACTION_WEIGHTS.get(inter.get("action", "VIEW"), 1.0)
        max_pop = max(popularity.values(), default=1.0) or 1.0

        ml_scores = self._ml_similarity_scores(filtered_dishes, user_interactions)
        used_ml = bool(ml_scores)

        scored_items: List[RecommendedItem] = []
        for dish in filtered_dishes:
            did = int(dish["id"])
            cat = (dish.get("category") or "").strip()
            pop_score = popularity.get(did, 0.0) / max_pop
            in_pref_cat = cat.lower() in preferred_categories
            ml_score = ml_scores.get(did, 0.0)

            if used_ml:
                score = 0.5 * ml_score + 0.3 * pop_score + (0.2 if in_pref_cat else 0.0)
            elif preferred_categories or all_interactions:
                score = 0.6 * pop_score + (0.4 if in_pref_cat else 0.0)
            else:
                score = 0.5
            score = round(min(1.0, score), 2)

            if in_pref_cat:
                reason = "Dans vos catégories préférées"
            elif ml_score >= 0.35:
                reason = "Similaire à vos commandes récentes (IA)"
            elif pop_score >= 0.5:
                reason = "Plat populaire auprès des clients"
            elif effective_max_cal is not None or effective_excluded:
                reason = "Compatible avec vos critères nutritionnels"
            else:
                reason = "Découverte recommandée pour vous"

            nutri = nutrition_cache.get(did, {})
            scored_items.append(
                RecommendedItem(
                    dishId=did, restaurantId=dish.get("restaurantId"), name=dish.get("name"),
                    category=cat or None, price=float(dish["price"]) if dish.get("price") is not None else None,
                    score=score, reason=reason, caloriesKcal=nutri.get("calories_kcal"),
                    allergens=nutri.get("allergens", []), available=bool(dish.get("available", True)),
                )
            )

        scored_items.sort(key=lambda x: x.score, reverse=True)
        top_items = scored_items[:limit]
        strategy = "HYBRID_ML" if used_ml else ("RULE_BASED" if (preferred_categories or all_interactions) else "COLD_START")
        now = datetime.now(timezone.utc)

        db.recommendation_results.insert_one(
            {"user_id": user_id, "item_ids": [i.dishId for i in top_items], "scores": [i.score for i in top_items],
             "reasons": [i.reason for i in top_items], "strategy": strategy, "generated_at": now}
        )
        return RecommendationResponse(
            userId=user_id, items=top_items, strategy=strategy,
            degraded=rest_degraded or nutri_degraded, generatedAt=now,
        )

    def _ml_similarity_scores(self, dishes: List[Dict[str, Any]], user_interactions: List[Dict[str, Any]]) -> Dict[int, float]:
        """Similarité cosinus TF-IDF (Scikit-learn) entre les plats et l'historique du client."""
        weights = {
            int(i["item_id"]): ACTION_WEIGHTS.get(i.get("action", "VIEW"), 1.0)
            for i in user_interactions if i.get("item_type") == "DISH"
        }
        if not weights or len(dishes) < 2:
            return {}

        texts = [f"{d.get('name', '')} {d.get('category', '')}".strip() or f"dish {d['id']}" for d in dishes]
        matrix = TfidfVectorizer().fit_transform(texts)
        user_vec = np.zeros((1, matrix.shape[1]))
        for idx, dish in enumerate(dishes):
            w = weights.get(int(dish["id"]), 0.0)
            if w > 0:
                user_vec += w * matrix[idx].toarray()

        if np.linalg.norm(user_vec) == 0:
            return {}
        sims = cosine_similarity(user_vec, matrix)[0]
        return {int(dishes[i]["id"]): float(max(0.0, sims[i])) for i in range(len(dishes))}


recommendation_engine = RecommendationEngine()
