package smart_nutrition_service.client;

/** Champs utiles de la réponse GET /api/dishes/{id} de restaurant-service. */
public record DishDto(Long id, Long restaurantId, String name) {
}
