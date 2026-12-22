# Food Waste Reduction Service — YummyGo

Microservice de réduction du gaspillage alimentaire pour la plateforme **YummyGo** (port `8086`, base PostgreSQL `food_waste_db`).

## Fonctionnalités

- Création, consultation, modification et désactivation d'offres anti-gaspillage sur des plats existants (vérification synchrone OpenFeign + Resilience4j auprès de `restaurant-service`)
- Réservation atomique avec verrou optimiste (`@Version`) anti-survente
- Confirmation et libération asynchrones via RabbitMQ (`OrderPaid`, `OrderItemPurchased`, `PaymentFailed`) avec idempotence (`processed_event`)
- Expiration automatique des offres échues et libération des réservations non confirmées après TTL (`food-waste.reservation-ttl-seconds`)
- Indicateurs d'invendus par restaurant et par période (`WasteMetrics`)

## Lancement

```bash
docker compose up -d
.\mvnw.cmd spring-boot:run
```

Swagger UI : `http://localhost:8086/swagger-ui.html` (ou via l'API Gateway : `http://localhost:8080/swagger-ui.html`).

## Tests

```bash
.\mvnw.cmd test
```
