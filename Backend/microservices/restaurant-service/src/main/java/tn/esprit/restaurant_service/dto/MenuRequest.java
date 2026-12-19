package tn.esprit.restaurant_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// active est optionnel : true par défaut à la création
public record MenuRequest(
		@NotBlank(message = "name is required")
		@Size(max = 120, message = "name must not exceed 120 characters")
		String name,

		Boolean active
) {
}
