# YummyGo dans Docker

Un seul fichier, `docker-compose.yml`, démarre toute la plateforme : PostgreSQL (une base par service), MongoDB, RabbitMQ, Keycloak, Eureka, l'API Gateway et les sept microservices.

## Avant de lancer

- Docker Desktop doit être ouvert (« Engine running »).
- Arrêtez les services lancés depuis IntelliJ : les ports 8761 et 8090 seraient déjà pris.
- Un PostgreSQL installé sur le PC peut rester allumé : celui de Docker utilise le port 5433.

## Lancer

Depuis le dossier `Backend/microservices` :

```
docker compose up -d --build
```

Le premier lancement prend plusieurs minutes, car Maven télécharge les dépendances de chaque service. Les suivants sont plus rapides.

## Vérifier

| Quoi | Adresse |
|---|---|
| Eureka : les 8 applications doivent être UP | http://localhost:8761 |
| Swagger commun, par la Gateway | http://localhost:8090/swagger-ui.html |
| RabbitMQ (guest / guest) | http://localhost:15672 |
| Keycloak (admin / admin) | http://localhost:8180 |

Obtenir un jeton et appeler une route protégée (PowerShell) :

```powershell
$token = (Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8180/realms/YummyGoKeycloak/protocol/openid-connect/token" `
  -ContentType "application/x-www-form-urlencoded" `
  -Body @{ grant_type="password"; client_id="apiGateway"; client_secret="yummygo-gateway-secret"; username="livreur"; password="livreur" }).access_token

Invoke-RestMethod -Uri "http://localhost:8090/deliveries" -Headers @{ Authorization = "Bearer $token" }
```

## Commandes utiles

```
docker compose ps                         # état des conteneurs
docker compose logs -f delivery-service   # journal d'un service
docker compose up -d --build delivery-service   # reconstruire un seul service après une modification
docker compose down                       # tout arrêter (les données restent)
docker compose down -v                    # tout arrêter et effacer les données
```

## Comment c'est construit

- **Dockerfile en deux étapes** pour chaque service Spring Boot : une image Maven compile le jar, puis une image JRE légère l'exécute.
- **Adresses par variables d'environnement** : dans un conteneur, `localhost` désigne le conteneur lui-même. Les services se joignent donc par leur nom (`postgres`, `rabbitmq`, `eureka-server`, `keycloak`). Sans Docker, les valeurs par défaut (`localhost`) restent valables.
- **Ordre de démarrage** : les services attendent que PostgreSQL, MongoDB et RabbitMQ répondent (`healthcheck` et `depends_on`).
- **Seule l'infrastructure est exposée** sur le PC. Les microservices ne sont joignables que par la Gateway, qui vérifie le jeton Keycloak.
- Les mots de passe sont des valeurs de développement, pas de production.
