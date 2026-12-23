# Backend – FoodExpress (microservices)

## Infrastructure

| Composant      | Port | Rôle                                                       |
|----------------|------|------------------------------------------------------------|
| eureka-server  | 8761 | Annuaire des services (dashboard : http://localhost:8761)  |
| api-gateway    | 8080 | Point d'entrée unique, route les requêtes vers les services |

Versions communes : **Java 17**, **Spring Boot 4.2.0**, **Spring Cloud 2026.0.0**.

### Build Maven

Depuis la racine du dépôt, compilez et testez les microservices avec le POM agrégateur :

```powershell
mvn -f Backend\microservices\pom.xml clean verify
```

### Démarrage (un terminal par commande)

Depuis la racine du dépôt, démarrez les services dans cet ordre :

```powershell
mvn -f Backend\microservices\pom.xml -pl eureka-server spring-boot:run
mvn -f Backend\microservices\pom.xml -pl api-gateway spring-boot:run
mvn -f Backend\microservices\pom.xml -pl restaurant-service spring-boot:run
```

Le service restaurant nécessite PostgreSQL disponible sur `localhost:5432` avec une base `restaurant_db`. Les identifiants sont configurables avec `DB_USERNAME` et `DB_PASSWORD` (valeurs par défaut : `postgres`).

Attendez environ 30 secondes : les services doivent apparaître sur http://localhost:8761.

> Si le port 8080 est déjà occupé sur votre machine (ex. Oracle Database / TNSLSNR),
> lancez la gateway sur un autre port : `mvn -f Backend\microservices\pom.xml -pl api-gateway spring-boot:run "-Dspring-boot.run.arguments=--server.port=8090"`

## Brancher votre service

### 1. Utiliser les mêmes versions

Dans votre `pom.xml`, même parent Spring Boot et même version Spring Cloud :

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.0</version>
    <relativePath/>
</parent>

<properties>
    <java.version>17</java.version>
    <spring-cloud.version>2026.0.0</spring-cloud.version>
</properties>

<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-dependencies</artifactId>
            <version>${spring-cloud.version}</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>
```

### 2. Ajouter la dépendance Eureka Client

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-netflix-eureka-client</artifactId>
</dependency>
```

### 3. Configurer `application.yaml`

```yaml
spring:
  application:
    name: restaurant-service   # nom EXACT, voir le tableau ci-dessous

server:
  port: 8081                   # port UNIQUE, voir le tableau ci-dessous

eureka:
  client:
    service-url:
      defaultZone: http://localhost:8761/eureka
  instance:
    prefer-ip-address: true
```

### Noms, ports et routes

Le `spring.application.name` doit être **exactement** celui-ci, sinon la gateway ne trouvera pas le service.

| Service                 | `spring.application.name` | Port | Routes exposées par la gateway |
|-------------------------|---------------------------|------|--------------------------------|
| Restaurants             | `restaurant-service`      | 8081 | `/api/restaurants/**`, `/api/menus/**`, `/api/categories/**`, `/api/dishes/**` |
| Utilisateurs            | `user-service`            | 8082 | `/users/**`                    |
| Livraisons              | `delivery-service`        | 8083 | `/deliveries/**`               |
| Commandes & paiements   | `order-payment-service`   | 8084 | `/orders/**`, `/payments/**`   |
| Nutrition intelligente  | `smart-nutrition-service` | 8085 | `/nutrition/**`                |
| Anti-gaspillage         | `food-waste-service`      | 8086 | `/food-waste/**`               |

### 4. Préfixer vos contrôleurs

La gateway transmet le chemin tel quel. Vos contrôleurs doivent donc commencer par le même préfixe :

```java
@RestController
@RequestMapping("/api/restaurants")
public class RestaurantController { ... }
```

Exemple : `GET http://localhost:8080/api/restaurants/1` → `restaurant-service` → `GET /api/restaurants/1`.

Si votre service a besoin d'un nouveau préfixe, il faut l'ajouter à sa route dans
`api-gateway/src/main/resources/application.yaml` (prévenir le groupe avant).

### 5. Appeler un autre service

Par son nom Eureka, avec OpenFeign : voir [COMMUNICATION_SYNCHRONE.md](COMMUNICATION_SYNCHRONE.md).

### Vérifier

1. Votre service apparaît en `UP` sur http://localhost:8761.
2. Un appel via la gateway (port 8080) répond. Une **503** veut dire que le service n'est pas
   (encore) enregistré dans Eureka : vérifiez le nom et la `defaultZone`.
