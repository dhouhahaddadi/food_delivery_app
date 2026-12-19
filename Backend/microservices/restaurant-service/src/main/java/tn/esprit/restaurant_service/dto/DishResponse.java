package tn.esprit.restaurant_service.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DishResponse(
		Long id,
		Long restaurantId,
		Long categoryId,
		String name,
		String description,
		BigDecimal price,
		String imageUrl,
		boolean available,
		Integer preparationTime,
		LocalDateTime createdAt,
		LocalDateTime updatedAt
) {
}
