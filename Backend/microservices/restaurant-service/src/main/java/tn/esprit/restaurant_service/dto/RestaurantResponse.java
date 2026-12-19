package tn.esprit.restaurant_service.dto;

import tn.esprit.restaurant_service.entity.RestaurantStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record RestaurantResponse(
		Long id,
		UUID ownerId,
		String name,
		String description,
		String cuisineType,
		String phone,
		String address,
		String city,
		Double latitude,
		Double longitude,
		RestaurantStatus status,
		LocalDateTime createdAt
) {
}
