package tn.esprit.restaurant_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.restaurant_service.dto.CategoryRequest;
import tn.esprit.restaurant_service.dto.CategoryResponse;
import tn.esprit.restaurant_service.dto.MenuRequest;
import tn.esprit.restaurant_service.dto.MenuResponse;
import tn.esprit.restaurant_service.entity.Category;
import tn.esprit.restaurant_service.entity.Menu;
import tn.esprit.restaurant_service.entity.Restaurant;
import tn.esprit.restaurant_service.exception.ConflictException;
import tn.esprit.restaurant_service.exception.ResourceNotFoundException;
import tn.esprit.restaurant_service.mapper.CatalogMapper;
import tn.esprit.restaurant_service.repository.CategoryRepository;
import tn.esprit.restaurant_service.repository.MenuRepository;

// Menus et catégories d'un restaurant
@Service
@Transactional(readOnly = true)
public class CatalogService {

	private final RestaurantService restaurantService;
	private final MenuRepository menuRepository;
	private final CategoryRepository categoryRepository;

	public CatalogService(RestaurantService restaurantService,
						  MenuRepository menuRepository,
						  CategoryRepository categoryRepository) {
		this.restaurantService = restaurantService;
		this.menuRepository = menuRepository;
		this.categoryRepository = categoryRepository;
	}

	// ---------- Menus ----------

	public MenuResponse findMenu(Long menuId) {
		return CatalogMapper.toResponse(getMenu(menuId));
	}

	@Transactional
	public MenuResponse createMenu(Long restaurantId, MenuRequest request) {
		Restaurant restaurant = restaurantService.getRestaurant(restaurantId);
		Menu menu = new Menu();
		menu.setName(request.name().trim());
		menu.setActive(request.active() == null || request.active());
		restaurant.addMenu(menu);
		return CatalogMapper.toResponse(menuRepository.save(menu));
	}

	@Transactional
	public MenuResponse updateMenu(Long menuId, MenuRequest request) {
		Menu menu = getMenu(menuId);
		menu.setName(request.name().trim());
		if (request.active() != null) {
			menu.setActive(request.active());
		}
		return CatalogMapper.toResponse(menu);
	}

	// Un menu qui contient des plats n'est pas supprimé : on le désactive (active = false)
	@Transactional
	public void deleteMenu(Long menuId) {
		Menu menu = getMenu(menuId);
		boolean hasDishes = menu.getCategories().stream().anyMatch(c -> !c.getDishes().isEmpty());
		if (hasDishes) {
			throw new ConflictException("Menu " + menuId + " still contains dishes: deactivate it instead (active = false)");
		}
		menu.getRestaurant().getMenus().remove(menu);
	}

	// ---------- Catégories ----------

	public CategoryResponse findCategory(Long categoryId) {
		return CatalogMapper.toResponse(getCategory(categoryId));
	}

	@Transactional
	public CategoryResponse createCategory(Long menuId, CategoryRequest request) {
		Menu menu = getMenu(menuId);
		Category category = new Category();
		category.setName(request.name().trim());
		category.setDisplayOrder(request.displayOrder() == null ? 0 : request.displayOrder());
		menu.addCategory(category);
		return CatalogMapper.toResponse(categoryRepository.save(category));
	}

	@Transactional
	public CategoryResponse updateCategory(Long categoryId, CategoryRequest request) {
		Category category = getCategory(categoryId);
		category.setName(request.name().trim());
		if (request.displayOrder() != null) {
			category.setDisplayOrder(request.displayOrder());
		}
		return CatalogMapper.toResponse(category);
	}

	// Une catégorie qui contient des plats n'est pas supprimée (les commandes gardent l'identifiant des plats)
	@Transactional
	public void deleteCategory(Long categoryId) {
		Category category = getCategory(categoryId);
		if (!category.getDishes().isEmpty()) {
			throw new ConflictException("Category " + categoryId + " still contains dishes: move or deactivate them first");
		}
		category.getMenu().getCategories().remove(category);
	}

	Category getCategory(Long categoryId) {
		return categoryRepository.findById(categoryId)
				.orElseThrow(() -> new ResourceNotFoundException("Category", categoryId));
	}

	private Menu getMenu(Long menuId) {
		return menuRepository.findById(menuId)
				.orElseThrow(() -> new ResourceNotFoundException("Menu", menuId));
	}
}
