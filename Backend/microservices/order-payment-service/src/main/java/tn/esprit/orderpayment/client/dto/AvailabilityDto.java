package tn.esprit.orderpayment.client.dto;

import java.math.BigDecimal;
import java.util.List;

/** Réponse de check-availability. reason : OK, NOT_FOUND, UNAVAILABLE, MENU_INACTIVE... */
public record AvailabilityDto(boolean allAvailable, List<Dish> dishes) {

    public record Dish(Long dishId, Long restaurantId, String name, BigDecimal price,
                       boolean available, String reason) {
    }
}
