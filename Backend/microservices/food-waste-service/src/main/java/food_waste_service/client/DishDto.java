package food_waste_service.client;

import java.math.BigDecimal;

/** Champs utiles de la réponse GET /api/dishes/{id} de restaurant-service. */
public record DishDto(Long id, Long restaurantId, String name, BigDecimal price, boolean available) {
}
