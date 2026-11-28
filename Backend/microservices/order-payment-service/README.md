# Order & Payment Service

Microservice **Order & Payment** de FoodExpress (AWD) — port **8084**, enregistré dans Eureka sous `order-payment-service`, exposé par la gateway via `/orders/**` et `/payments/**`.

## Prérequis
- Java 17, PostgreSQL, base `order_payment_db` créée (pgAdmin)
- Variables d'environnement (IntelliJ > Run Configuration) : `DB_USERNAME` (défaut `postgres`), `DB_PASSWORD`

## Lancement (dans cet ordre)
1. `eureka-server` (8761)
2. `api-gateway` (8080)
3. `order-payment-service` (8084) — chercher `registration status: 204`

## Tests
- Eureka : http://localhost:8761 (attendre ~30 s)
- Direct : http://localhost:8084/orders/hello
- Via gateway : http://localhost:8080/orders/hello

## Endpoints
| Méthode | URL | Description |
|---|---|---|
| GET | /orders/hello | test |
| POST | /orders | créer un panier `{"userId":1,"restaurantId":1}` |
| GET | /orders/{id} | consulter une commande |
| GET | /orders?userId=1 | commandes d'un utilisateur |

## Structure
`entity` · `repository` · `dto` · `mapper` · `service` · `controller` · `exception`
