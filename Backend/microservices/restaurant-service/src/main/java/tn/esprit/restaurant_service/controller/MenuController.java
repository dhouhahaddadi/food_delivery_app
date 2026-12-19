package tn.esprit.restaurant_service.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.restaurant_service.dto.CategoryRequest;
import tn.esprit.restaurant_service.dto.CategoryResponse;
import tn.esprit.restaurant_service.dto.MenuRequest;
import tn.esprit.restaurant_service.dto.MenuResponse;
import tn.esprit.restaurant_service.service.CatalogService;

import java.net.URI;

@RestController
@RequestMapping("/api/menus")
public class MenuController {

	private final CatalogService catalogService;

	public MenuController(CatalogService catalogService) {
		this.catalogService = catalogService;
	}

	// GET /api/menus/{id} : menu avec ses catégories et plats (200, 404)
	@GetMapping("/{id}")
	public MenuResponse findById(@PathVariable Long id) {
		return catalogService.findMenu(id);
	}

	// PUT /api/menus/{id} : renommer / activer / désactiver (200, 400, 404)
	@PutMapping("/{id}")
	public MenuResponse update(@PathVariable Long id, @Valid @RequestBody MenuRequest request) {
		return catalogService.updateMenu(id, request);
	}

	// DELETE /api/menus/{id} : seulement si le menu ne contient aucun plat (204, 404, 409)
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		catalogService.deleteMenu(id);
		return ResponseEntity.noContent().build();
	}

	// POST /api/menus/{id}/categories : créer une catégorie dans le menu (201, 400, 404)
	@PostMapping("/{id}/categories")
	public ResponseEntity<CategoryResponse> createCategory(@PathVariable Long id,
														   @Valid @RequestBody CategoryRequest request) {
		CategoryResponse created = catalogService.createCategory(id, request);
		URI uri = ServletUriComponentsBuilder.fromCurrentContextPath()
				.path("/api/categories/{categoryId}").buildAndExpand(created.id()).toUri();
		return ResponseEntity.created(uri).body(created);
	}
}
