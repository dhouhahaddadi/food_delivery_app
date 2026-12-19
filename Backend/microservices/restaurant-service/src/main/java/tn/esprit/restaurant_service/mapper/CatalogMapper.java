package tn.esprit.restaurant_service.mapper;

import tn.esprit.restaurant_service.dto.CategoryResponse;
import tn.esprit.restaurant_service.dto.DishRequest;
import tn.esprit.restaurant_service.dto.DishResponse;
import tn.esprit.restaurant_service.dto.MenuResponse;
import tn.esprit.restaurant_service.entity.Category;
import tn.esprit.restaurant_service.entity.Dish;
import tn.esprit.restaurant_service.entity.Menu;

// Conversions du catalogue : menu -> catégorie -> plat
public final class CatalogMapper {

	private CatalogMapper() {
	}

	public static MenuResponse toResponse(Menu m) {
		return new MenuResponse(
				m.getId(),
				m.getRestaurant().getId(),
				m.getName(),
				m.isActive(),
				m.getCategories().stream().map(CatalogMapper::toResponse).toList()
		);
	}

	public static CategoryResponse toResponse(Category c) {
		return new CategoryResponse(
				c.getId(),
				c.getMenu().getId(),
				c.getName(),
				c.getDisplayOrder(),
				c.getDishes().stream().map(CatalogMapper::toResponse).toList()
		);
	}

	public static DishResponse toResponse(Dish d) {
		return new DishResponse(
				d.getId(),
				d.getRestaurant().getId(),
				d.getCategory().getId(),
				d.getName(),
				d.getDescription(),
				d.getPrice(),
				d.getImageUrl(),
				d.isAvailable(),
				d.getPreparationTime(),
				d.getCreatedAt(),
				d.getUpdatedAt()
		);
	}

	// Copie les champs modifiables du plat (hors catégorie, gérée par le service)
	public static void apply(DishRequest request, Dish d) {
		d.setName(request.name().trim());
		d.setDescription(request.description());
		d.setPrice(request.price());
		d.setImageUrl(request.imageUrl());
		d.setPreparationTime(request.preparationTime());
		if (request.available() != null) {
			d.setAvailable(request.available());
		}
	}
}
