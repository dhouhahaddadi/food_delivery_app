package tn.esprit.restaurant_service.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.restaurant_service.entity.RestaurantStatus;

public record StatusRequest(
		@NotNull(message = "status is required (ACTIVE or SUSPENDED)")
		RestaurantStatus status
) {
}
