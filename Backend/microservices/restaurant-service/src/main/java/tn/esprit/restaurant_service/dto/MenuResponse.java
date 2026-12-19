package tn.esprit.restaurant_service.dto;

import java.util.List;

public record MenuResponse(
		Long id,
		Long restaurantId,
		String name,
		boolean active,
		List<CategoryResponse> categories
) {
}
