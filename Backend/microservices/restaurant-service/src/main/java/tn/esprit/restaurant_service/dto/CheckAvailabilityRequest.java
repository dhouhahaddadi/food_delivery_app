package tn.esprit.restaurant_service.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

// Appel interne (ex. Order & Payment) : vérifie existence, prix et disponibilité des plats.
// restaurantId est optionnel : s'il est fourni, tous les plats doivent appartenir à ce restaurant.
public record CheckAvailabilityRequest(
		Long restaurantId,

		@NotEmpty(message = "dishIds must contain at least one dish")
		List<@NotNull(message = "dishIds must not contain null") Long> dishIds
) {
}
