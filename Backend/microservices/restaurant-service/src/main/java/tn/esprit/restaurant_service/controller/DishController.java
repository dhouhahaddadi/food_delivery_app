package tn.esprit.restaurant_service.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.restaurant_service.dto.AvailabilityRequest;
import tn.esprit.restaurant_service.dto.CheckAvailabilityRequest;
import tn.esprit.restaurant_service.dto.CheckAvailabilityResponse;
import tn.esprit.restaurant_service.dto.DishRequest;
import tn.esprit.restaurant_service.dto.DishResponse;
import tn.esprit.restaurant_service.service.DishService;

@RestController
@RequestMapping("/api/dishes")
public class DishController {

	private final DishService dishService;

	public DishController(DishService dishService) {
		this.dishService = dishService;
	}

	// GET /api/dishes/{id} (200, 404)
	@GetMapping("/{id}")
	public DishResponse findById(@PathVariable Long id) {
		return dishService.findById(id);
	}

	// PUT /api/dishes/{id} : modifier un plat (200, 400, 404)
	@PutMapping("/{id}")
	public DishResponse update(@PathVariable Long id, @Valid @RequestBody DishRequest request) {
		return dishService.updateDish(id, request);
	}

	// PATCH /api/dishes/{id}/availability : changer la disponibilité (200, 400, 404)
	@PatchMapping("/{id}/availability")
	public DishResponse changeAvailability(@PathVariable Long id, @Valid @RequestBody AvailabilityRequest request) {
		return dishService.changeAvailability(id, request.available());
	}

	// POST /api/dishes/check-availability : vérifier des plats (interne)
	// 200 si tous sont disponibles, 409 sinon (le corps détaille la raison pour chaque plat)
	@PostMapping("/check-availability")
	public ResponseEntity<CheckAvailabilityResponse> checkAvailability(
			@Valid @RequestBody CheckAvailabilityRequest request) {
		CheckAvailabilityResponse response = dishService.checkAvailability(request);
		HttpStatus status = response.allAvailable() ? HttpStatus.OK : HttpStatus.CONFLICT;
		return ResponseEntity.status(status).body(response);
	}
}
