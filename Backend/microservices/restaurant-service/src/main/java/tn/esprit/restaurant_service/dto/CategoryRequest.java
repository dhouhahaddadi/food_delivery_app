package tn.esprit.restaurant_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

// displayOrder est optionnel : 0 par défaut
public record CategoryRequest(
		@NotBlank(message = "name is required")
		@Size(max = 80, message = "name must not exceed 80 characters")
		String name,

		@PositiveOrZero(message = "displayOrder must be positive or zero")
		Integer displayOrder
) {
}
