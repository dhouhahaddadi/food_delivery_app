package tn.esprit.restaurant_service.dto;

import java.math.BigDecimal;
import java.util.List;

// 200 si allAvailable = true, 409 sinon (le détail par plat indique la raison)
public record CheckAvailabilityResponse(
		boolean allAvailable,
		List<DishAvailability> dishes
) {

	public enum Reason {
		OK,
		NOT_FOUND,
		UNAVAILABLE,
		MENU_INACTIVE,
		RESTAURANT_SUSPENDED,
		WRONG_RESTAURANT
	}

	public record DishAvailability(
			Long dishId,
			Long restaurantId,
			String name,
			BigDecimal price,
			boolean available,
			Reason reason
	) {
	}
}
