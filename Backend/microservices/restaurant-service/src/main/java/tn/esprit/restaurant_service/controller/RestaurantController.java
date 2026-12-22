package tn.esprit.restaurant_service.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.restaurant_service.dto.DishRequest;
import tn.esprit.restaurant_service.dto.DishResponse;
import tn.esprit.restaurant_service.dto.MenuRequest;
import tn.esprit.restaurant_service.dto.MenuResponse;
import tn.esprit.restaurant_service.dto.OpeningHoursRequest;
import tn.esprit.restaurant_service.dto.OpeningHoursResponse;
import tn.esprit.restaurant_service.dto.RestaurantMenuResponse;
import tn.esprit.restaurant_service.dto.RestaurantRequest;
import tn.esprit.restaurant_service.dto.RestaurantResponse;
import tn.esprit.restaurant_service.dto.StatusRequest;
import tn.esprit.restaurant_service.entity.RestaurantStatus;
import tn.esprit.restaurant_service.messaging.RestaurantEventPublisher;
import tn.esprit.restaurant_service.service.CatalogService;
import tn.esprit.restaurant_service.service.DishService;
import tn.esprit.restaurant_service.service.RestaurantService;

import java.net.URI;
import java.util.List;

// Préfixe /api/restaurants : la gateway transmet le chemin tel quel
@RestController
@RequestMapping("/api/restaurants")
public class RestaurantController {

	private final RestaurantService restaurantService;
	private final CatalogService catalogService;
	private final DishService dishService;
	private final RestaurantEventPublisher eventPublisher;

	public RestaurantController(RestaurantService restaurantService,
								CatalogService catalogService,
								DishService dishService,
								RestaurantEventPublisher eventPublisher) {
		this.restaurantService = restaurantService;
		this.catalogService = catalogService;
		this.dishService = dishService;
		this.eventPublisher = eventPublisher;
	}

	// GET /api/restaurants?city=Tunis&status=ACTIVE : consulter les restaurants (filtres optionnels)
	@GetMapping
	public List<RestaurantResponse> findAll(@RequestParam(required = false) String city,
											@RequestParam(required = false) RestaurantStatus status) {
		return restaurantService.findAll(city, status);
	}

	// GET /api/restaurants/{id} (200, 404)
	@GetMapping("/{id}")
	public RestaurantResponse findById(@PathVariable Long id) {
		return restaurantService.findById(id);
	}

	// POST /api/restaurants : créer un restaurant (201, 400)
	@PostMapping
	public ResponseEntity<RestaurantResponse> create(@Valid @RequestBody RestaurantRequest request) {
		RestaurantResponse created = restaurantService.create(request);
		return ResponseEntity.created(location(created.id())).body(created);
	}

	// PUT /api/restaurants/{id} : modifier la fiche (200, 400, 404)
	@PutMapping("/{id}")
	public RestaurantResponse update(@PathVariable Long id, @Valid @RequestBody RestaurantRequest request) {
		return restaurantService.update(id, request);
	}

	// PATCH /api/restaurants/{id}/status : ACTIVE ou SUSPENDED (200, 400, 404)
	@PatchMapping("/{id}/status")
	public RestaurantResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
		return restaurantService.changeStatus(id, request.status());
	}

	// GET /api/restaurants/{id}/menu : menus actifs, catégories et plats (200, 404)
	@GetMapping("/{id}/menu")
	public RestaurantMenuResponse getMenu(@PathVariable Long id) {
		return restaurantService.getMenu(id);
	}

	// POST /api/restaurants/{id}/menus : créer un menu (201, 400, 404)
	@PostMapping("/{id}/menus")
	public ResponseEntity<MenuResponse> createMenu(@PathVariable Long id, @Valid @RequestBody MenuRequest request) {
		MenuResponse created = catalogService.createMenu(id, request);
		URI uri = ServletUriComponentsBuilder.fromCurrentContextPath()
				.path("/api/menus/{menuId}").buildAndExpand(created.id()).toUri();
		return ResponseEntity.created(uri).body(created);
	}

	// POST /api/restaurants/{id}/dishes : ajouter un plat dans une catégorie du restaurant (201, 400, 404)
	@PostMapping("/{id}/dishes")
	public ResponseEntity<DishResponse> addDish(@PathVariable Long id, @Valid @RequestBody DishRequest request) {
		DishResponse created = dishService.addDish(id, request);
		URI uri = ServletUriComponentsBuilder.fromCurrentContextPath()
				.path("/api/dishes/{dishId}").buildAndExpand(created.id()).toUri();
		return ResponseEntity.created(uri).body(created);
	}

	// GET /api/restaurants/{id}/opening-hours (200, 404)
	@GetMapping("/{id}/opening-hours")
	public List<OpeningHoursResponse> getOpeningHours(@PathVariable Long id) {
		return restaurantService.getOpeningHours(id);
	}

	// PUT /api/restaurants/{id}/opening-hours : remplace les horaires de la semaine (200, 400, 404)
	@PutMapping("/{id}/opening-hours")
	public List<OpeningHoursResponse> replaceOpeningHours(
			@PathVariable Long id,
			@RequestBody @Size(max = 7, message = "at most 7 days") List<@Valid OpeningHoursRequest> request) {
		return restaurantService.replaceOpeningHours(id, request);
	}

	// POST /api/restaurants/{id}/orders/{orderId}/ready : déclare la commande prête et publie OrderReadyForDelivery
	@PostMapping("/{id}/orders/{orderId}/ready")
	public ResponseEntity<Void> markOrderReady(@PathVariable Long id,
											   @PathVariable Long orderId,
											   @RequestParam(required = false) Long userId) {
		restaurantService.findById(id);
		eventPublisher.publishOrderReadyForDelivery(orderId, id, userId);
		return ResponseEntity.accepted().build();
	}

	private URI location(Long id) {
		return ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(id).toUri();
	}
}
