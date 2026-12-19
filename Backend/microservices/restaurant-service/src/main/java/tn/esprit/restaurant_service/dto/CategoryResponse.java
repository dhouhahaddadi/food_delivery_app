package tn.esprit.restaurant_service.dto;

import java.util.List;

public record CategoryResponse(
		Long id,
		Long menuId,
		String name,
		int displayOrder,
		List<DishResponse> dishes
) {
}
