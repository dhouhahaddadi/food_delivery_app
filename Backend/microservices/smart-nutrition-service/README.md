# Smart Nutrition Service — YummyGo

Microservice de gestion des fiches nutritionnelles et des allergènes pour la plateforme **YummyGo** (port `8085`, base PostgreSQL `nutrition_db`).

## Fonctionnalités

- Fiches nutritionnelles par plat (`NutritionInfo` : calories, macronutriments, fibres, sodium, source, statut de vérification `VERIFIED` / `UNVERIFIED` / `MISSING`)
- Référentiel des 14 allergènes obligatoires (`Allergen`) et niveau de présence (`CONTAINS` / `MAY_CONTAIN`)
- Filtrage multicritères (`maxCalories`, `excludeAllergens`, `restaurantId`, `verifiedOnly`)
- Vérification synchrone OpenFeign + Resilience4j auprès de `restaurant-service`
- Événements RabbitMQ (`yummygo.events`) : publication de `NutritionInfoUpdated` et consommation idempotente de `DishDeleted`

## Lancement

```bash
docker compose up -d
.\mvnw.cmd spring-boot:run
```

Swagger UI : `http://localhost:8085/swagger-ui.html` (ou via l'API Gateway : `http://localhost:8080/swagger-ui.html`).

## Tests

```bash
.\mvnw.cmd test
```
