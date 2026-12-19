package tn.esprit.restaurant_service.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.restaurant_service.dto.CategoryRequest;
import tn.esprit.restaurant_service.dto.CategoryResponse;
import tn.esprit.restaurant_service.service.CatalogService;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

	private final CatalogService catalogService;

	public CategoryController(CatalogService catalogService) {
		this.catalogService = catalogService;
	}

	// GET /api/categories/{id} : catégorie avec ses plats (200, 404)
	@GetMapping("/{id}")
	public CategoryResponse findById(@PathVariable Long id) {
		return catalogService.findCategory(id);
	}

	// PUT /api/categories/{id} : renommer / changer l'ordre d'affichage (200, 400, 404)
	@PutMapping("/{id}")
	public CategoryResponse update(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
		return catalogService.updateCategory(id, request);
	}

	// DELETE /api/categories/{id} : seulement si elle ne contient aucun plat (204, 404, 409)
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		catalogService.deleteCategory(id);
		return ResponseEntity.noContent().build();
	}
}
