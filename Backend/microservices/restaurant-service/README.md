# Restaurant Service

Source de vérité du restaurant, de son menu, des plats, des prix standard et des disponibilités.
Responsable : Dhouha Haddadi.

| Élément        | Valeur                                       |
|----------------|----------------------------------------------|
| Nom Eureka     | `restaurant-service`                          |
| Port           | 8081                                          |
| Base           | PostgreSQL `restaurant_db` (à créer à la main) |
| Swagger        | http://localhost:8081/swagger-ui.html         |

## Modèle

Hiérarchie par composition : **Restaurant → Menu → Category → Dish**, plus **OpeningHours** (horaires par jour).

- `owner_id` (UUID) référence l'utilisateur du User Service : simple identifiant, aucune clé étrangère entre services.
- Les autres services ne stockent que `dish_id` et `restaurant_id` ; le prix est revérifié via `check-availability`.
- Contraintes : `price >= 0`, `available = true` par défaut, unicité `(restaurant_id, day_of_week)`.
- Index : `dish(category_id)`, `dish(available)`, `menu(restaurant_id)`.
- Pas de suppression de restaurant ni de plat : on **suspend** le restaurant (`status = SUSPENDED`)
  et on **désactive** le plat (`available = false`), car les commandes gardent leurs identifiants.

## API (via la gateway : http://localhost:8080)

### Restaurants

| Méthode | URI                                    | Description                                    | Codes         |
|---------|----------------------------------------|------------------------------------------------|---------------|
| GET     | `/api/restaurants?city=&status=`       | Consulter les restaurants (filtres optionnels) | 200           |
| GET     | `/api/restaurants/{id}`                | Fiche d'un restaurant                          | 200, 404      |
| POST    | `/api/restaurants`                     | Créer un restaurant                            | 201, 400      |
| PUT     | `/api/restaurants/{id}`                | Modifier la fiche                              | 200, 400, 404 |
| PATCH   | `/api/restaurants/{id}/status`         | `ACTIVE` / `SUSPENDED`                         | 200, 400, 404 |
| GET     | `/api/restaurants/{id}/menu`           | Menus actifs, catégories, plats et horaires    | 200, 404      |
| GET     | `/api/restaurants/{id}/opening-hours`  | Horaires                                       | 200, 404      |
| PUT     | `/api/restaurants/{id}/opening-hours`  | Remplacer les horaires de la semaine           | 200, 400, 404 |

### Menus et catégories

| Méthode | URI                               | Description                              | Codes         |
|---------|-----------------------------------|------------------------------------------|---------------|
| POST    | `/api/restaurants/{id}/menus`     | Créer un menu                            | 201, 400, 404 |
| GET     | `/api/menus/{id}`                 | Menu avec catégories et plats            | 200, 404      |
| PUT     | `/api/menus/{id}`                 | Renommer / activer / désactiver          | 200, 400, 404 |
| DELETE  | `/api/menus/{id}`                 | Supprimer (seulement s'il est vide)      | 204, 404, 409 |
| POST    | `/api/menus/{id}/categories`      | Créer une catégorie                      | 201, 400, 404 |
| GET     | `/api/categories/{id}`            | Catégorie avec ses plats                 | 200, 404      |
| PUT     | `/api/categories/{id}`            | Renommer / changer l'ordre d'affichage   | 200, 400, 404 |
| DELETE  | `/api/categories/{id}`            | Supprimer (seulement si elle est vide)   | 204, 404, 409 |

### Plats

| Méthode | URI                                | Description                           | Codes         |
|---------|------------------------------------|---------------------------------------|---------------|
| POST    | `/api/restaurants/{id}/dishes`     | Ajouter un plat (dans une catégorie)  | 201, 400, 404 |
| GET     | `/api/dishes/{id}`                 | Détail d'un plat                      | 200, 404      |
| PUT     | `/api/dishes/{id}`                 | Modifier un plat                      | 200, 400, 404 |
| PATCH   | `/api/dishes/{id}/availability`    | Changer la disponibilité              | 200, 400, 404 |
| POST    | `/api/dishes/check-availability`   | Vérifier des plats (appel interne)    | 200, 409      |

Les codes **403** de la conception arriveront avec Keycloak (vérification que l'appelant est le propriétaire).

## Exemple complet

```http
POST /api/restaurants
{ "ownerId": "3f1c2a4e-8b7d-4c1e-9a2b-5d6e7f8a9b0c", "name": "Le Gourmet",
  "cuisineType": "Tunisienne", "address": "12 rue de Marseille", "city": "Tunis" }

POST /api/restaurants/1/menus
{ "name": "Carte principale" }

POST /api/menus/1/categories
{ "name": "Plats", "displayOrder": 1 }

POST /api/restaurants/1/dishes
{ "categoryId": 1, "name": "Couscous", "price": 18.50, "preparationTime": 25 }

PUT /api/restaurants/1/opening-hours
[ { "dayOfWeek": "MONDAY", "openTime": "11:00", "closeTime": "23:00" },
  { "dayOfWeek": "SUNDAY", "closed": true } ]

GET /api/restaurants/1/menu
```

### check-availability (pour Order & Payment)

```http
POST /api/dishes/check-availability
{ "restaurantId": 1, "dishIds": [1, 2] }
```

Réponse **200** si tous les plats sont commandables, **409** sinon. Le corps est le même dans les deux cas :

```json
{
  "allAvailable": false,
  "dishes": [
    { "dishId": 1, "restaurantId": 1, "name": "Couscous", "price": 18.50, "available": true,  "reason": "OK" },
    { "dishId": 2, "restaurantId": 1, "name": "Brik",     "price": 4.00,  "available": false, "reason": "UNAVAILABLE" }
  ]
}
```

Raisons possibles : `OK`, `NOT_FOUND`, `UNAVAILABLE`, `MENU_INACTIVE`, `RESTAURANT_SUSPENDED`, `WRONG_RESTAURANT`.
Utiliser le `price` renvoyé comme prix unitaire de la commande.

## Lancer

1. PostgreSQL démarré, base `restaurant_db` créée.
2. Lancer eureka-server, puis api-gateway, puis ce service.
3. Mot de passe PostgreSQL différent de `postgres` : variable d'environnement `DB_PASSWORD`
   dans la configuration de lancement IntelliJ.

Tests : `./mvnw test` (base H2 en mémoire, ni PostgreSQL ni Eureka nécessaires).
