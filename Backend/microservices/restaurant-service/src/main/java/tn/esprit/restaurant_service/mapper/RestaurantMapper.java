package tn.esprit.restaurant_service.mapper;

import tn.esprit.restaurant_service.dto.OpeningHoursRequest;
import tn.esprit.restaurant_service.dto.OpeningHoursResponse;
import tn.esprit.restaurant_service.dto.RestaurantRequest;
import tn.esprit.restaurant_service.dto.RestaurantResponse;
import tn.esprit.restaurant_service.entity.OpeningHours;
import tn.esprit.restaurant_service.entity.Restaurant;

public final class RestaurantMapper {

	private RestaurantMapper() {
	}

	public static RestaurantResponse toResponse(Restaurant r) {
		return new RestaurantResponse(
				r.getId(),
				r.getOwnerId(),
				r.getName(),
				r.getDescription(),
				r.getCuisineType(),
				r.getPhone(),
				r.getAddress(),
				r.getCity(),
				r.getLatitude(),
				r.getLongitude(),
				r.getStatus(),
				r.getCreatedAt()
		);
	}

	// Copie les champs modifiables (création et PUT)
	public static void apply(RestaurantRequest request, Restaurant r) {
		r.setOwnerId(request.ownerId());
		r.setName(request.name().trim());
		r.setDescription(request.description());
		r.setCuisineType(request.cuisineType());
		r.setPhone(request.phone());
		r.setAddress(request.address().trim());
		r.setCity(request.city().trim());
		r.setLatitude(request.latitude());
		r.setLongitude(request.longitude());
	}

	public static OpeningHoursResponse toResponse(OpeningHours h) {
		return new OpeningHoursResponse(h.getId(), h.getDayOfWeek(), h.getOpenTime(), h.getCloseTime(), h.isClosed());
	}

	public static OpeningHours toEntity(OpeningHoursRequest request) {
		OpeningHours h = new OpeningHours();
		h.setDayOfWeek(request.dayOfWeek());
		h.setClosed(request.isClosed());
		// Un jour fermé n'a pas d'horaires
		h.setOpenTime(request.isClosed() ? null : request.openTime());
		h.setCloseTime(request.isClosed() ? null : request.closeTime());
		return h;
	}
}
