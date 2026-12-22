# Recommendation Service — YummyGo

Microservice IA de recommandation personnalisée de plats pour la plateforme **YummyGo**.

## Stack technique

- **Framework** : Python 3.10+, FastAPI, Pydantic v2
- **IA / Scoring** : Scikit-learn (`TfidfVectorizer`, `cosine_similarity`) + règles simples (popularité, catégories préférées, filtrage calories/allergènes)
- **Base de données** : MongoDB (`recommendation_db` : `interactions`, `user_preferences`, `recommendation_results` avec TTL, `dish_nutrition_cache`, `processed_events`)
- **Découverte & Gateway** : Eureka (`recommendation-service`, port `8087`) + Spring Cloud Gateway (`/recommendations/**`, `/interactions/**`, `/preferences/**`)
- **Événements asynchrones** : RabbitMQ (`yummygo.events` — consommation idempotente de `OrderPaid`, `OrderItemPurchased`, `NutritionInfoUpdated`, `DishDeleted`)

## Endpoints principaux

- `GET /recommendations/users/{userId}` — Générer des suggestions personnalisées (`restaurantId`, `limit`, `maxCalories`, `excludeAllergens`)
- `POST /interactions` — Enregistrer une interaction (`VIEW`, `FAVORITE`, `ORDER`)
- `GET /interactions/users/{userId}` — Historique des interactions
- `GET /preferences/{userId}` — Consulter les préférences utilisateur
- `PUT /preferences/{userId}` — Créer ou mettre à jour les préférences
- `GET /health` — État du service et de MongoDB
- `GET /swagger-ui.html` / `GET /v3/api-docs` — Documentation OpenAPI

## Lancement local

```bash
docker compose up -d
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8087 --reload
```

## Tests

```bash
pytest -v
```
