package tn.esprit.restaurant_service;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Tests de bout en bout de l'API (base H2 en mémoire, voir src/test/resources/application.yaml)
@SpringBootTest
@AutoConfigureMockMvc
class RestaurantApiIntegrationTests {

	private static final String OWNER = "3f1c2a4e-8b7d-4c1e-9a2b-5d6e7f8a9b0c";

	@Autowired
	private MockMvc mvc;

	// ---------- Parcours complet ----------

	@Test
	void fullCatalogFlow() throws Exception {
		long restaurantId = createRestaurant("Le Gourmet", "Tunis");
		long menuId = createMenu(restaurantId, "Carte principale");
		long categoryId = createCategory(menuId, "Plats", 1);

		String dishJson = """
				{"categoryId": %d, "name": "Couscous", "description": "Agneau et legumes",
				 "price": 18.50, "preparationTime": 25}
				""".formatted(categoryId);
		String body = send(post("/api/restaurants/" + restaurantId + "/dishes"), dishJson)
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", containsString("/api/dishes/")))
				.andExpect(jsonPath("$.restaurantId").value(restaurantId))
				.andExpect(jsonPath("$.categoryId").value(categoryId))
				.andExpect(jsonPath("$.available").value(true))
				.andExpect(jsonPath("$.price").value(18.50))
				.andReturn().getResponse().getContentAsString();
		long dishId = ((Number) JsonPath.read(body, "$.id")).longValue();

		// Le menu public expose le plat
		mvc.perform(get("/api/restaurants/" + restaurantId + "/menu"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.restaurantName").value("Le Gourmet"))
				.andExpect(jsonPath("$.menus", hasSize(1)))
				.andExpect(jsonPath("$.menus[0].categories[0].dishes[0].name").value("Couscous"));

		// Modifier le plat
		send(put("/api/dishes/" + dishId), """
				{"categoryId": %d, "name": "Couscous royal", "price": 22.00}
				""".formatted(categoryId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Couscous royal"))
				.andExpect(jsonPath("$.price").value(22.00));

		// Désactiver le plat -> check-availability répond 409
		send(patch("/api/dishes/" + dishId + "/availability"), "{\"available\": false}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.available").value(false));
		checkAvailability(restaurantId, dishId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.allAvailable").value(false))
				.andExpect(jsonPath("$.dishes[0].reason").value("UNAVAILABLE"));

		// Réactiver -> 200 avec le prix actuel
		send(patch("/api/dishes/" + dishId + "/availability"), "{\"available\": true}")
				.andExpect(status().isOk());
		checkAvailability(restaurantId, dishId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.allAvailable").value(true))
				.andExpect(jsonPath("$.dishes[0].price").value(22.00))
				.andExpect(jsonPath("$.dishes[0].reason").value("OK"));
	}

	// ---------- Restaurants ----------

	@Test
	void listFiltersByCityAndStatus() throws Exception {
		long sfax = createRestaurant("Chez Sfax", "Sfax");
		createRestaurant("Sousse Grill", "Sousse");
		send(patch("/api/restaurants/" + sfax + "/status"), "{\"status\": \"SUSPENDED\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("SUSPENDED"));

		mvc.perform(get("/api/restaurants").param("city", "sfax").param("status", "SUSPENDED"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].name").value("Chez Sfax"));
	}

	@Test
	void createRestaurantRejectsInvalidBody() throws Exception {
		send(post("/api/restaurants"), "{\"ownerId\": \"" + OWNER + "\", \"city\": \"Tunis\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.name").exists())
				.andExpect(jsonPath("$.errors.address").exists());
	}

	@Test
	void unknownRestaurantReturns404() throws Exception {
		mvc.perform(get("/api/restaurants/999999")).andExpect(status().isNotFound());
		mvc.perform(get("/api/restaurants/999999/menu")).andExpect(status().isNotFound());
	}

	@Test
	void updateRestaurant() throws Exception {
		long id = createRestaurant("Ancien nom", "Tunis");
		send(put("/api/restaurants/" + id), restaurantJson("Nouveau nom", "Bizerte"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Nouveau nom"))
				.andExpect(jsonPath("$.city").value("Bizerte"));
	}

	// ---------- Plats : règles métier ----------

	@Test
	void dishRejectsNegativePrice() throws Exception {
		long restaurantId = createRestaurant("Prix", "Tunis");
		long categoryId = createCategory(createMenu(restaurantId, "Carte"), "Entrees", 0);
		send(post("/api/restaurants/" + restaurantId + "/dishes"),
				"{\"categoryId\": " + categoryId + ", \"name\": \"Brik\", \"price\": -1}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.price").exists());
	}

	@Test
	void dishCannotUseCategoryOfAnotherRestaurant() throws Exception {
		long r1 = createRestaurant("Resto 1", "Tunis");
		long r2 = createRestaurant("Resto 2", "Tunis");
		long categoryOfR2 = createCategory(createMenu(r2, "Carte"), "Plats", 0);
		send(post("/api/restaurants/" + r1 + "/dishes"),
				"{\"categoryId\": " + categoryOfR2 + ", \"name\": \"Brik\", \"price\": 4}")
				.andExpect(status().isBadRequest());
	}

	@Test
	void checkAvailabilityReportsEachReason() throws Exception {
		long restaurantId = createRestaurant("Raisons", "Tunis");
		long menuId = createMenu(restaurantId, "Carte");
		long dishId = createDish(restaurantId, createCategory(menuId, "Plats", 0), "Ojja", "9.00");
		long otherRestaurant = createRestaurant("Autre", "Tunis");

		// Plat inexistant
		checkAvailability(restaurantId, 999999L)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.dishes[0].reason").value("NOT_FOUND"));
		// Mauvais restaurant
		checkAvailability(otherRestaurant, dishId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.dishes[0].reason").value("WRONG_RESTAURANT"));
		// Menu désactivé
		send(put("/api/menus/" + menuId), "{\"name\": \"Carte\", \"active\": false}").andExpect(status().isOk());
		checkAvailability(restaurantId, dishId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.dishes[0].reason").value("MENU_INACTIVE"));
		// Restaurant suspendu (prioritaire sur le menu)
		send(patch("/api/restaurants/" + restaurantId + "/status"), "{\"status\": \"SUSPENDED\"}");
		checkAvailability(restaurantId, dishId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.dishes[0].reason").value("RESTAURANT_SUSPENDED"));
	}

	// ---------- Menus et catégories ----------

	@Test
	void menuWithDishesCannotBeDeletedButEmptyCategoryCan() throws Exception {
		long restaurantId = createRestaurant("Suppression", "Tunis");
		long menuId = createMenu(restaurantId, "Carte");
		createDish(restaurantId, createCategory(menuId, "Plats", 0), "Lablabi", "5.00");
		long emptyCategory = createCategory(menuId, "Desserts", 2);

		mvc.perform(delete("/api/menus/" + menuId)).andExpect(status().isConflict());
		mvc.perform(delete("/api/categories/" + emptyCategory)).andExpect(status().isNoContent());
		mvc.perform(get("/api/categories/" + emptyCategory)).andExpect(status().isNotFound());
	}

	@Test
	void inactiveMenuIsHiddenFromPublicMenu() throws Exception {
		long restaurantId = createRestaurant("Menus", "Tunis");
		createMenu(restaurantId, "Carte du jour");
		long oldMenu = createMenu(restaurantId, "Ancienne carte");
		send(put("/api/menus/" + oldMenu), "{\"name\": \"Ancienne carte\", \"active\": false}");

		mvc.perform(get("/api/restaurants/" + restaurantId + "/menu"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.menus", hasSize(1)))
				.andExpect(jsonPath("$.menus[0].name").value("Carte du jour"));
	}

	// ---------- Horaires ----------

	@Test
	void openingHoursCanBeReplaced() throws Exception {
		long id = createRestaurant("Horaires", "Tunis");
		String week = """
				[{"dayOfWeek": "MONDAY", "openTime": "11:00", "closeTime": "23:00"},
				 {"dayOfWeek": "SUNDAY", "closed": true}]
				""";
		send(put("/api/restaurants/" + id + "/opening-hours"), week)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)));
		// Remplacer une seconde fois (vérifie la contrainte unique restaurant + jour)
		send(put("/api/restaurants/" + id + "/opening-hours"), week)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].dayOfWeek").value("MONDAY"))
				.andExpect(jsonPath("$[1].closed").value(true));
	}

	@Test
	void openingHoursRejectInconsistentData() throws Exception {
		long id = createRestaurant("Horaires KO", "Tunis");
		send(put("/api/restaurants/" + id + "/opening-hours"), """
				[{"dayOfWeek": "MONDAY", "openTime": "11:00", "closeTime": "23:00"},
				 {"dayOfWeek": "MONDAY", "openTime": "12:00", "closeTime": "22:00"}]
				""").andExpect(status().isBadRequest());
		send(put("/api/restaurants/" + id + "/opening-hours"), """
				[{"dayOfWeek": "TUESDAY", "openTime": "23:00", "closeTime": "11:00"}]
				""").andExpect(status().isBadRequest());
	}

	// ---------- Outils ----------

	private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
							   String json) throws Exception {
		return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions checkAvailability(long restaurantId, long dishId) throws Exception {
		return send(post("/api/dishes/check-availability"),
				"{\"restaurantId\": " + restaurantId + ", \"dishIds\": [" + dishId + "]}");
	}

	private long createRestaurant(String name, String city) throws Exception {
		return idOf(send(post("/api/restaurants"), restaurantJson(name, city)).andExpect(status().isCreated()));
	}

	private long createMenu(long restaurantId, String name) throws Exception {
		return idOf(send(post("/api/restaurants/" + restaurantId + "/menus"), "{\"name\": \"" + name + "\"}")
				.andExpect(status().isCreated()));
	}

	private long createCategory(long menuId, String name, int order) throws Exception {
		return idOf(send(post("/api/menus/" + menuId + "/categories"),
				"{\"name\": \"" + name + "\", \"displayOrder\": " + order + "}")
				.andExpect(status().isCreated()));
	}

	private long createDish(long restaurantId, long categoryId, String name, String price) throws Exception {
		return idOf(send(post("/api/restaurants/" + restaurantId + "/dishes"),
				"{\"categoryId\": " + categoryId + ", \"name\": \"" + name + "\", \"price\": " + price + "}")
				.andExpect(status().isCreated()));
	}

	private static String restaurantJson(String name, String city) {
		return """
				{"ownerId": "%s", "name": "%s", "cuisineType": "Tunisienne",
				 "address": "12 rue de Marseille", "city": "%s", "latitude": 36.8, "longitude": 10.18}
				""".formatted(OWNER, name, city);
	}

	private static long idOf(ResultActions result) throws Exception {
		String body = result.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}
}
