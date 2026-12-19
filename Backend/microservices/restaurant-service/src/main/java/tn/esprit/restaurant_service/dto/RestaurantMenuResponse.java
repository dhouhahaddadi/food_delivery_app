package tn.esprit.restaurant_service.dto;

import tn.esprit.restaurant_service.entity.RestaurantStatus;

import java.util.List;

// Réponse de GET /api/restaurants/{id}/menu : le restaurant, ses horaires et ses menus actifs avec leurs plats
public record RestaurantMenuResponse(
		Long restaurantId,
		String restaurantName,
		RestaurantStatus status,
		List<OpeningHoursResponse> openingHours,
		List<MenuResponse> menus
) {
}
