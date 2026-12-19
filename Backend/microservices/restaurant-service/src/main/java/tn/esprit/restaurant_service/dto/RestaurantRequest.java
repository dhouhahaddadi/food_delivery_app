package tn.esprit.restaurant_service.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RestaurantRequest(
		@NotNull(message = "ownerId is required")
		UUID ownerId,

		@NotBlank(message = "name is required")
		@Size(max = 120, message = "name must not exceed 120 characters")
		String name,

		String description,

		@Size(max = 60, message = "cuisineType must not exceed 60 characters")
		String cuisineType,

		@Size(max = 30, message = "phone must not exceed 30 characters")
		String phone,

		@NotBlank(message = "address is required")
		@Size(max = 255, message = "address must not exceed 255 characters")
		String address,

		@NotBlank(message = "city is required")
		@Size(max = 80, message = "city must not exceed 80 characters")
		String city,

		@DecimalMin(value = "-90.0", message = "latitude must be between -90 and 90")
		@DecimalMax(value = "90.0", message = "latitude must be between -90 and 90")
		Double latitude,

		@DecimalMin(value = "-180.0", message = "longitude must be between -180 and 180")
		@DecimalMax(value = "180.0", message = "longitude must be between -180 and 180")
		Double longitude
) {
}
