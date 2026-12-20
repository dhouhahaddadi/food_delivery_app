# Communication synchrone (Eureka + OpenFeign)

Responsable : Dhouha Haddadi.

Un service appelle un autre **par son nom Eureka**, sans URL ni port. Il attend la réponse avant de continuer.

## Qui appelle qui

| Appelant | Appelé | Requête | Quand | Effet |
|---|---|---|---|---|
| order-payment | restaurant | `POST /api/dishes/check-availability` | ajout d'un plat, confirmation | prix figé dans la ligne, 409 si non commandable |
| order-payment | user | `GET /users/{id}` | confirmation, détails | 404 si inconnu, 409 si compte désactivé |
| order-payment | restaurant | `GET /api/restaurants/{id}` | `GET /orders/{id}/details` | commande enrichie |
| order-payment | food-waste | `GET /food-waste/offers/{id}` | ajout d'un plat avec `offerId` | prix réduit |
| order-payment | food-waste | `POST /food-waste/offers/{id}/reservations` | confirmation | quantité réservée |
| order-payment | food-waste | `DELETE /food-waste/reservations?orderId=` | annulation, confirmation échouée | quantité rendue |
| delivery | user | `GET /users/{id}` | création d'une livraison, d'un livreur | adresse, nom et téléphone du client, rôle `DRIVER` vérifié |
| delivery | restaurant | `GET /api/restaurants/{id}` | création d'une livraison | adresse de retrait |
| food-waste | restaurant | `GET /api/dishes/{id}` | création d'une offre | existence, propriétaire, prix normal |
| smart-nutrition | restaurant | `GET /api/dishes/{id}` | création ou remplacement d'une fiche | existence, propriétaire |

`user-service` et `restaurant-service` n'appellent personne.

## Comment c'est construit

Dans chaque service appelant :

- `client/*Client.java` : interface `@FeignClient(name = "...")` ; les DTO ne reprennent que les champs utiles ;
- `client/RemoteCaller.java` : point de passage de tous les appels, circuit breaker et traduction des erreurs ;
- `config/CircuitBreakerConfiguration.java` : réglages Resilience4j ;
- `application.yaml` : timeouts (connexion 2 s, lecture 3 s) et journal des appels (`---> GET http://...`).

## Erreurs distantes

| Situation | Réponse de l'appelant |
|---|---|
| Ressource introuvable dans le service appelé | 404 |
| Refus métier (plat indisponible, stock insuffisant...) | 409 |
| Réponse illisible ou inattendue | 502 |
| Service arrêté, absent d'Eureka, trop lent, en erreur 5xx ou circuit ouvert | 503 |

Le circuit s'ouvre quand la moitié des 10 derniers appels échouent (5 appels minimum). Les appels suivants
répondent 503 tout de suite, puis on réessaie après 10 s. Les 404 et 409 ne comptent pas comme des pannes.

En cas d'erreur, rien n'est enregistré : la commande reste un panier et le client peut réessayer.
Si une réservation d'offre échoue pendant la confirmation, celles déjà faites sont libérées.

## Tester

Tests automatiques, sans PostgreSQL ni Eureka : `./mvnw test` dans chaque service.

À la main : démarrer Eureka, la gateway, puis les services, et attendre environ 30 s.

| N° | Scénario (via http://localhost:8080) | Attendu |
|---|---|---|
| 1 | `POST /orders/{id}/items` avec `{"dishId":1,"quantity":2}` | 201, prix du restaurant |
| 2 | `PATCH /api/dishes/1/availability` avec `{"available":false}`, puis scénario 1 | 409 |
| 3 | Scénario 1 avec un `dishId` inconnu | 404 |
| 4 | Arrêter `user-service`, puis `PUT /orders/{id}/confirm` | 503, la commande reste `CART` |
| 5 | Ajouter un plat avec `"offerId"`, puis confirmer | prix réduit, stock de l'offre diminué |
| 6 | Regarder la console d'`order-payment-service` | lignes `---> POST http://restaurant-service/...` |

## Points d'accroche pour les autres parties

**Asynchrone (RabbitMQ)**
- `OrderPaid` → delivery : appeler `DeliveryService.create(...)`. Il appelle User et Restaurant lui-même.
  `POST /deliveries` sert en attendant l'événement ; le rapport prévoit de le retirer ensuite.
- `OrderPaid` / `OrderItemPurchased` → food-waste : appeler `WasteOfferService.confirmOrder(orderId)`.
  **Tant que ce n'est pas branché, une offre payée reste `RESERVED`** et `quantitySold` ne bouge pas.
- `PaymentFailed` → food-waste : appeler `releaseOrder(orderId)`. La libération après un délai (TTL) reste à
  ajouter en même temps que la confirmation : seule, elle remettrait en vente des portions déjà payées.
- `DishDeleted` → nutrition : appeler `NutritionService.delete(dishId)`.

**Sécurité (Keycloak)**
- Food Waste et Nutrition comparent le propriétaire du plat au `restaurantId` **envoyé dans la requête** :
  à remplacer par celui du jeton.
- Les appels Feign devront transmettre le jeton (`RequestInterceptor`).
- Routes internes à ne pas exposer aux clients : `check-availability` et les réservations d'offres.
- `GET /users/me` n'existe pas encore : il dépend du jeton.

**Docker**
- `defaultZone` et les URL des bases pointent vers `localhost` : à surcharger par variables d'environnement.
