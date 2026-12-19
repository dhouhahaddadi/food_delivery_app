package tn.esprit.restaurant_service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

// Utilisé pour POST /api/restaurants/{id}/dishes et PUT /api/dishes/{id}.
// available est optionnel : true par défaut à la création.
public record DishRequest(
		@NotNull(message = "categoryId is required")
		Long categoryId,

		@NotBlank(message = "name is required")
		@Size(max = 120, message = "name must not exceed 120 characters")
		String name,

		String description,

		@NotNull(message = "price is required")
		@DecimalMin(value = "0.00", message = "price must be positive or zero")
		@Digits(integer = 8, fraction = 2, message = "price must have at most 8 digits and 2 decimals")
		BigDecimal price,

		@Size(max = 255, message = "imageUrl must not exceed 255 characters")
		String imageUrl,

		Boolean available,

		@Positive(message = "preparationTime must be positive (minutes)")
		Integer preparationTime
) {
}
