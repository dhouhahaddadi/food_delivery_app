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
| GET | /orders/{id}/details | commande + client + restaurant |
| POST | /orders/{id}/items | ajouter un plat `{"dishId":1,"quantity":2,"offerId":null}` ; prix donné par restaurant-service |
| DELETE | /orders/{id}/items/{itemId} | retirer un plat |
| PUT | /orders/{id}/confirm | vérifie l'utilisateur et les plats, réserve les offres |
| PUT | /orders/{id}/cancel | annuler (libère les offres) |
| POST | /payments | payer `{"orderId":1,"method":"CARD"}` |
| GET | /payments/{id} | consulter un paiement |

Appels vers les autres services : [COMMUNICATION_SYNCHRONE.md](../../../Documentation/COMMUNICATION_SYNCHRONE.md)

## Structure
`entity` · `repository` · `dto` · `mapper` · `service` · `controller` · `exception`
