package tn.esprit.restaurant_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.restaurant_service.dto.OpeningHoursRequest;
import tn.esprit.restaurant_service.dto.OpeningHoursResponse;
import tn.esprit.restaurant_service.dto.RestaurantMenuResponse;
import tn.esprit.restaurant_service.dto.RestaurantRequest;
import tn.esprit.restaurant_service.dto.RestaurantResponse;
import tn.esprit.restaurant_service.entity.Menu;
import tn.esprit.restaurant_service.entity.Restaurant;
import tn.esprit.restaurant_service.entity.RestaurantStatus;
import tn.esprit.restaurant_service.exception.BusinessValidationException;
import tn.esprit.restaurant_service.exception.ResourceNotFoundException;
import tn.esprit.restaurant_service.mapper.CatalogMapper;
import tn.esprit.restaurant_service.mapper.RestaurantMapper;
import tn.esprit.restaurant_service.repository.RestaurantRepository;

import java.time.DayOfWeek;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class RestaurantService {

	private final RestaurantRepository restaurantRepository;

	public RestaurantService(RestaurantRepository restaurantRepository) {
		this.restaurantRepository = restaurantRepository;
	}

	public List<RestaurantResponse> findAll(String city, RestaurantStatus status) {
		String cityFilter = (city == null || city.isBlank()) ? null : city.trim();
		return restaurantRepository.search(cityFilter, status).stream()
				.map(RestaurantMapper::toResponse)
				.toList();
	}

	public RestaurantResponse findById(Long id) {
		return RestaurantMapper.toResponse(getRestaurant(id));
	}

	@Transactional
	public RestaurantResponse create(RestaurantRequest request) {
		Restaurant restaurant = new Restaurant();
		RestaurantMapper.apply(request, restaurant);
		restaurant.setStatus(RestaurantStatus.ACTIVE);
		return RestaurantMapper.toResponse(restaurantRepository.save(restaurant));
	}

	@Transactional
	public RestaurantResponse update(Long id, RestaurantRequest request) {
		Restaurant restaurant = getRestaurant(id);
		RestaurantMapper.apply(request, restaurant);
		return RestaurantMapper.toResponse(restaurant);
	}

	// Pas de suppression : un restaurant est suspendu (les commandes passées gardent son identifiant)
	@Transactional
	public RestaurantResponse changeStatus(Long id, RestaurantStatus status) {
		Restaurant restaurant = getRestaurant(id);
		restaurant.setStatus(status);
		return RestaurantMapper.toResponse(restaurant);
	}

	// Vue publique : seuls les menus actifs sont exposés
	public RestaurantMenuResponse getMenu(Long id) {
		Restaurant restaurant = getRestaurant(id);
		return new RestaurantMenuResponse(
				restaurant.getId(),
				restaurant.getName(),
				restaurant.getStatus(),
				restaurant.getOpeningHours().stream().map(RestaurantMapper::toResponse).toList(),
				restaurant.getMenus().stream()
						.filter(Menu::isActive)
						.map(CatalogMapper::toResponse)
						.toList()
		);
	}

	public List<OpeningHoursResponse> getOpeningHours(Long id) {
		return getRestaurant(id).getOpeningHours().stream()
				.map(RestaurantMapper::toResponse)
				.toList();
	}

	// Remplace les horaires de la semaine (un élément par jour, 7 au maximum)
	@Transactional
	public List<OpeningHoursResponse> replaceOpeningHours(Long id, List<OpeningHoursRequest> requests) {
		validateOpeningHours(requests);
		Restaurant restaurant = getRestaurant(id);

		restaurant.getOpeningHours().clear();
		// Supprime les anciennes lignes avant d'insérer les nouvelles (contrainte unique restaurant_id + day_of_week)
		restaurantRepository.flush();

		requests.stream()
				.map(RestaurantMapper::toEntity)
				.forEach(restaurant::addOpeningHours);
		restaurantRepository.flush();

		return restaurant.getOpeningHours().stream()
				.sorted((a, b) -> a.getDayOfWeek().compareTo(b.getDayOfWeek()))
				.map(RestaurantMapper::toResponse)
				.toList();
	}

	Restaurant getRestaurant(Long id) {
		return restaurantRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Restaurant", id));
	}

	private void validateOpeningHours(List<OpeningHoursRequest> requests) {
		Set<DayOfWeek> seen = EnumSet.noneOf(DayOfWeek.class);
		for (OpeningHoursRequest h : requests) {
			if (!seen.add(h.dayOfWeek())) {
				throw new BusinessValidationException("dayOfWeek " + h.dayOfWeek() + " is defined more than once");
			}
			if (h.isClosed()) {
				continue;
			}
			if (h.openTime() == null || h.closeTime() == null) {
				throw new BusinessValidationException(
						"openTime and closeTime are required for " + h.dayOfWeek() + " (or set closed = true)");
			}
			if (!h.openTime().isBefore(h.closeTime())) {
				throw new BusinessValidationException("openTime must be before closeTime for " + h.dayOfWeek());
			}
		}
	}
}
