# YummyGo — Dossier Technique : Recommendation Service

## 1. Présentation du microservice

### 1.1 Mission
**Recommendation Service** est le microservice intelligent (IA) de la plateforme **YummyGo**. Il génère des suggestions personnalisées de plats pour chaque client à partir de son historique d'interactions (`VIEW`, `FAVORITE`, `ORDER`), de ses préférences alimentaires (catégories favorites, calories maximales, allergènes à exclure) et de la popularité globale, tout en garantissant que seuls les plats disponibles sont proposés.

### 1.2 Responsabilités et limites
- **Ce qu'il fait** :
  - Collecter les signaux d'interactions (`VIEW`, `FAVORITE`, `ORDER`) via REST et RabbitMQ.
  - Gérer le profil de préférences utilisateur (`preferredCategories`, `excludedAllergens`, `maxCalories`, `dietType`).
  - Calculer un score hybride (Scikit-learn TF-IDF + règles métier) et retourner les plats classés avec une explication lisible (`reason`).
  - Écarter les plats indisponibles (appel synchrone vers `restaurant-service`) et filtrer selon les contraintes nutritionnelles et allergènes (`dish_nutrition_cache` / `smart-nutrition-service`).
- **Ce qu'il ne fait pas** :
  - Il ne possède ni les utilisateurs (`user-service`), ni les restaurants et menus (`restaurant-service`), ni les fiches nutritionnelles officielles (`smart-nutrition-service`), ni les commandes (`order-payment-service`).
  - **Dégradation gracieuse** : s'il tombe ou si un service distant est indisponible, le parcours de commande n'est jamais bloqué.

### 1.3 Justification du découpage et choix technologiques
- **Stack Python / FastAPI / Scikit-learn** : adaptée au calcul de similarité et au Machine Learning léger (`TfidfVectorizer`, `cosine_similarity`, `numpy`).
- **Base MongoDB (`recommendation_db`)** : adaptée aux documents flexibles (listes de catégories, allergènes, vecteurs de scores), au fort volume d'interactions en écriture et à l'expiration automatique des résultats via un **index TTL**.

---

## 2. Modèle de données (MongoDB — `recommendation_db`)

| Collection | Attributs principaux | Rôle & Index |
|---|---|---|
| `interactions` | `_id`, `user_id`, `item_type` (`DISH` \| `RESTAURANT` \| `CATEGORY`), `item_id`, `action` (`VIEW` \| `FAVORITE` \| `ORDER`), `category`, `restaurant_id`, `timestamp` | Historique des signaux utilisateur. Index sur `(user_id, timestamp)` et `(item_id, item_type)`. |
| `user_preferences` | `_id`, `user_id` (unique), `preferred_categories`, `excluded_allergens`, `max_calories`, `diet_type`, `updated_at` | Préférences et contraintes alimentaires du client. Index unique sur `user_id`. |
| `recommendation_results` | `_id`, `user_id`, `item_ids`, `scores`, `reasons`, `strategy`, `generated_at` | Cache des suggestions générées. Index sur `(user_id, generated_at)` + **index TTL** sur `generated_at` (`3600s` par défaut). |
| `dish_nutrition_cache` | `_id`, `dish_id` (unique), `restaurant_id`, `calories_kcal`, `allergens`, `verification_status`, `updated_at` | Réplique locale alimentée par `NutritionInfoUpdated` et nettoyée par `DishDeleted`. |
| `processed_events` | `_id`, `event_id` (unique), `processed_at` | Table technique d'idempotence pour les événements RabbitMQ. |

---

## 3. Moteur IA simple (`app/engine.py`)

Le moteur `RecommendationEngine` combine un modèle **Scikit-learn** léger et des règles simples (`HYBRID_ML`, `RULE_BASED`, `COLD_START`) :
1. **Filtrage disponibilité & nutrition** :
   - Récupère les plats disponibles via `restaurant-service` (avec fallback sur `dish_nutrition_cache` si `restaurant-service` est indisponible, `degraded=true`).
   - Exclut les plats dépassant `maxCalories` ou contenant un allergène de `excludedAllergens`.
2. **IA / Content-Based Filtering (Scikit-learn)** :
   - Vectorisation **TF-IDF** (`TfidfVectorizer`) sur le nom et la catégorie des plats.
   - Calcul de **similarité cosinus** (`cosine_similarity`) entre le vecteur profil du client (pondéré par `ORDER`: `3.0`, `FAVORITE`: `2.0`, `VIEW`: `1.0`) et chaque plat du menu.
3. **Score final simple et explicable** :
   - Mode `HYBRID_ML` : `0.5 * similarité_IA + 0.3 * popularité + 0.2 (si catégorie préférée)`.
   - Sinon (`RULE_BASED` / `COLD_START`) : règles simples par popularité et préférences (ou `0.5` sans historique).
   - Génération d'une explication claire (`reason`) pour chaque plat recommandé.

---

## 4. Contrat d'API REST & Intégration Gateway

Port du service : **`8087`**. Documentation OpenAPI exposée sur `/v3/api-docs` et `/swagger-ui.html` (et agrégée dans `api-gateway` sur `http://localhost:8080/swagger-ui.html`).

| Méthode | URI | Rôle | Codes HTTP |
|---|---|---|---|
| `GET` | `/recommendations/users/{user_id}` | Générer des suggestions (`restaurantId`, `limit`, `maxCalories`, `excludeAllergens`) | `200`, `400` |
| `POST` | `/interactions` | Enregistrer une interaction (`VIEW`, `FAVORITE`, `ORDER`) | `201`, `400`, `422` |
| `GET` | `/interactions/users/{user_id}` | Lister les interactions d'un client | `200`, `400` |
| `GET` | `/preferences/{user_id}` | Consulter les préférences d'un client | `200`, `400`, `404` |
| `PUT` | `/preferences/{user_id}` | Créer ou mettre à jour les préférences | `200`, `400`, `422` |
| `GET` | `/health` | État du service et de MongoDB | `200` |

Routes configurées dans `api-gateway` (`lb://recommendation-service`) : `/recommendations/**`, `/interactions/**`, `/preferences/**`.

---

## 5. Communications inter-services & Résilience

### 5.1 Synchrone (`httpx` + découverte Eureka)
- **`recommendation-service` → `restaurant-service`** : `GET /api/restaurants` et `GET /api/restaurants/{id}/menu` pour obtenir les plats disponibles (timeouts `2s` connexion / `3s` lecture). Si `restaurant-service` est indisponible, `recommendation-service` bascule sur son cache local et retourne `degraded: true`.
- **`recommendation-service` → `smart-nutrition-service`** *(optionnel)* : `GET /nutrition/dishes` si le cache local est vide et que des filtres nutritionnels sont demandés, avec fallback gracieux en cas d'indisponibilité.

### 5.2 Asynchrone (RabbitMQ — exchange `yummygo.events`, file `recommendation.events`)
| Événement consommé | Émetteur | Routing key | Effet dans `recommendation-service` |
|---|---|---|---|
| `OrderPaid` / `OrderItemPurchased` | `order-payment-service` | `order.paid`, `order.item.purchased` | Enregistre des interactions `ORDER` et met à jour `preferred_categories` |
| `NutritionInfoUpdated` | `smart-nutrition-service` | `nutrition.info.updated` | Met à jour `dish_nutrition_cache` (calories, allergènes, statut) |
| `DishDeleted` | `restaurant-service` | `restaurant.dish.deleted` | Supprime le plat de `dish_nutrition_cache` |

Tous les événements utilisent l'enveloppe commune (`eventId`, `eventType`, `occurredAt`, `aggregateId`, `payload`) et sont dédupliqués via `processed_events`.

---

## 6. Architecture logicielle, conteneurisation et tests

```text
Backend/microservices/recommendation-service/
├── app/
│   ├── __init__.py
│   ├── models.py        # Configuration, connexion MongoDB & schémas Pydantic
│   ├── services.py      # Eureka, clients REST, RabbitMQ & moteur IA Scikit-learn
│   └── main.py          # Point d'entrée FastAPI, lifespan, routes REST & OpenAPI
├── tests/
│   └── test_recommendation.py # Tests unitaires et d'intégration (mongomock)
├── requirements.txt
├── Dockerfile
├── docker-compose.yml   # MongoDB 7 + RabbitMQ 3 Management
└── README.md
```
