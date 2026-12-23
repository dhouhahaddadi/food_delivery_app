-- Une base par microservice (aucune base partagée).
-- Exécuté une seule fois, au premier démarrage du conteneur postgres.
CREATE DATABASE restaurant_db;
CREATE DATABASE user_db;
CREATE DATABASE delivery_db;
CREATE DATABASE order_payment_db;
CREATE DATABASE nutrition_db;
CREATE DATABASE food_waste_db;
