# Étape 1 : compilation du jar avec Maven (Java 17)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
# Le cache garde les dépendances Maven entre deux builds (plus rapide la 2e fois)
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -q -DskipTests package

# Étape 2 : image finale légère, avec seulement le JRE et le jar
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/smart-nutrition-service-*.jar app.jar
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "app.jar"]
