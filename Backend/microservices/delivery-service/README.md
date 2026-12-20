# Delivery Service

Microservice **Delivery** de YummyGo : livreurs, livraisons, suivi de position.
Java 17 · Spring Boot 4.2.0 · Spring Cloud 2026.0.0 · PostgreSQL (`delivery_db`) · port **8083**.
Nom Eureka : `delivery-service`. Route gateway : `/deliveries/**`.

## Lancer

1. Créer la base `delivery_db` dans PostgreSQL (port 5432), ou `docker compose up -d`.
2. Lancer `eureka-server`, puis `api-gateway`, puis ce service :

```bash
./mvnw spring-boot:run
```

Le mot de passe de la base se met dans les variables d'environnement `DB_USERNAME` / `DB_PASSWORD`
(configuration de lancement IntelliJ), jamais dans le code.

## Endpoints

Tous passent par la gateway : `http://localhost:8080/...`

| Méthode | URI | Rôle | Codes |
|---|---|---|---|
| POST | /deliveries | Créer une livraison (`orderId`, `userId`, `restaurantId`) ; adresses, nom et téléphone du client relevés auprès de User et Restaurant | 201, 400, 404, 409, 503 |
| GET | /deliveries/{id} | Consulter | 200, 404 |
| GET | /deliveries?status=&orderId= | Lister | 200 |
| GET | /deliveries/{id}/history | Historique des statuts | 200, 404 |
| PUT | /deliveries/{id}/assign/{driverId} | Affecter un livreur | 200, 404, 409 |
| PUT | /deliveries/{id}/status | Changer le statut | 200, 400, 404, 409 |
| GET | /deliveries/{id}/tracking | Suivre la livraison | 200, 404 |
| POST | /deliveries/drivers | Créer un livreur (utilisateur actif de rôle `DRIVER`) | 201, 400, 404, 409, 503 |
| GET | /deliveries/drivers?available= | Lister les livreurs | 200 |
| GET | /deliveries/drivers/{id} | Consulter un livreur | 200, 404 |
| PATCH | /deliveries/drivers/{id}/availability | Changer la disponibilité | 200, 400, 404, 409 |
| PUT | /deliveries/drivers/{id}/location | Mettre à jour la position | 200, 400, 404 |

Les routes livreurs sont sous `/deliveries/drivers` pour passer par la route `/deliveries/**` de la gateway.

Cycle de vie : PENDING → ASSIGNED → PICKED_UP → ON_THE_WAY → DELIVERED (ou CANCELLED).

## À ajouter

RabbitMQ (consomme `OrderReadyForDelivery`, publie `DeliveryAssigned` et `DeliveryCompleted`),
sécurité. Les appels synchrones sont décrits dans [COMMUNICATION_SYNCHRONE.md](../../../Documentation/COMMUNICATION_SYNCHRONE.md).
