package tn.esprit.restaurant_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.restaurant_service.dto.CheckAvailabilityRequest;
import tn.esprit.restaurant_service.dto.CheckAvailabilityResponse;
import tn.esprit.restaurant_service.dto.CheckAvailabilityResponse.DishAvailability;
import tn.esprit.restaurant_service.dto.CheckAvailabilityResponse.Reason;
import tn.esprit.restaurant_service.dto.DishRequest;
import tn.esprit.restaurant_service.dto.DishResponse;
import tn.esprit.restaurant_service.entity.Category;
import tn.esprit.restaurant_service.entity.Dish;
import tn.esprit.restaurant_service.entity.Restaurant;
import tn.esprit.restaurant_service.entity.RestaurantStatus;
import tn.esprit.restaurant_service.exception.BusinessValidationException;
import tn.esprit.restaurant_service.exception.ResourceNotFoundException;
import tn.esprit.restaurant_service.mapper.CatalogMapper;
import tn.esprit.restaurant_service.messaging.RestaurantEventPublisher;
import tn.esprit.restaurant_service.repository.DishRepository;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DishService {

	private final RestaurantService restaurantService;
	private final CatalogService catalogService;
	private final DishRepository dishRepository;
	private final RestaurantEventPublisher eventPublisher;

	public DishService(RestaurantService restaurantService,
					   CatalogService catalogService,
					   DishRepository dishRepository,
					   RestaurantEventPublisher eventPublisher) {
		this.restaurantService = restaurantService;
		this.catalogService = catalogService;
		this.dishRepository = dishRepository;
		this.eventPublisher = eventPublisher;
	}

	public DishResponse findById(Long dishId) {
		return CatalogMapper.toResponse(getDish(dishId));
	}

	// POST /api/restaurants/{id}/dishes : la catégorie doit appartenir à ce restaurant
	@Transactional
	public DishResponse addDish(Long restaurantId, DishRequest request) {
		Restaurant restaurant = restaurantService.getRestaurant(restaurantId);
		Category category = getCategoryOfRestaurant(request.categoryId(), restaurant.getId());

		Dish dish = new Dish();
		CatalogMapper.apply(request, dish);
		category.addDish(dish);
		return CatalogMapper.toResponse(dishRepository.saveAndFlush(dish));
	}

	// PUT /api/dishes/{id} : le plat peut changer de catégorie, mais reste dans le même restaurant
	@Transactional
	public DishResponse updateDish(Long dishId, DishRequest request) {
		Dish dish = getDish(dishId);
		Long restaurantId = dish.getRestaurant().getId();

		if (!dish.getCategory().getId().equals(request.categoryId())) {
			Category newCategory = getCategoryOfRestaurant(request.categoryId(), restaurantId);
			dish.getCategory().getDishes().remove(dish);
			newCategory.addDish(dish);
		}
		CatalogMapper.apply(request, dish);
		return CatalogMapper.toResponse(dishRepository.saveAndFlush(dish));
	}

	// PATCH /api/dishes/{id}/availability : activer / désactiver un plat (pas de suppression)
	@Transactional
	public DishResponse changeAvailability(Long dishId, boolean available) {
		Dish dish = getDish(dishId);
		dish.setAvailable(available);
		Dish saved = dishRepository.saveAndFlush(dish);
		if (!available) {
			eventPublisher.publishDishDeleted(saved.getId(), saved.getRestaurant().getId());
		}
		return CatalogMapper.toResponse(saved);
	}

	// POST /api/dishes/check-availability : appel interne avant de valider une commande.
	// Renvoie le prix actuel de chaque plat (le prix est toujours revérifié ici).
	public CheckAvailabilityResponse checkAvailability(CheckAvailabilityRequest request) {
		List<Long> ids = new ArrayList<>(new LinkedHashSet<>(request.dishIds()));
		Map<Long, Dish> found = dishRepository.findAllWithHierarchyByIdIn(ids).stream()
				.collect(Collectors.toMap(Dish::getId, Function.identity()));

		List<DishAvailability> results = ids.stream()
				.map(id -> evaluate(id, found.get(id), request.restaurantId()))
				.toList();
		boolean allAvailable = results.stream().allMatch(DishAvailability::available);
		return new CheckAvailabilityResponse(allAvailable, results);
	}

	private DishAvailability evaluate(Long dishId, Dish dish, Long expectedRestaurantId) {
		if (dish == null) {
			return new DishAvailability(dishId, null, null, null, false, Reason.NOT_FOUND);
		}
		Restaurant restaurant = dish.getRestaurant();
		Reason reason;
		if (expectedRestaurantId != null && !Objects.equals(restaurant.getId(), expectedRestaurantId)) {
			reason = Reason.WRONG_RESTAURANT;
		} else if (restaurant.getStatus() == RestaurantStatus.SUSPENDED) {
			reason = Reason.RESTAURANT_SUSPENDED;
		} else if (!dish.getCategory().getMenu().isActive()) {
			reason = Reason.MENU_INACTIVE;
		} else if (!dish.isAvailable()) {
			reason = Reason.UNAVAILABLE;
		} else {
			reason = Reason.OK;
		}
		return new DishAvailability(
				dish.getId(), restaurant.getId(), dish.getName(), dish.getPrice(), reason == Reason.OK, reason);
	}

	private Category getCategoryOfRestaurant(Long categoryId, Long restaurantId) {
		Category category = catalogService.getCategory(categoryId);
		if (!category.getMenu().getRestaurant().getId().equals(restaurantId)) {
			throw new BusinessValidationException(
					"Category " + categoryId + " does not belong to restaurant " + restaurantId);
		}
		return category;
	}

	private Dish getDish(Long dishId) {
		return dishRepository.findById(dishId)
				.orElseThrow(() -> new ResourceNotFoundException("Dish", dishId));
	}
}
