package smart_nutrition_service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class NutritionIntegrationTests {

    static final RemoteStub RESTAURANT = new RemoteStub();

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.restaurant-service[0].uri", RESTAURANT::url);
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    smart_nutrition_service.messaging.NutritionEventListener eventListener;

    @BeforeEach
    void dishes() {
        RESTAURANT.reset();
        for (int dish = 1; dish <= 9; dish++) {
            RESTAURANT.on("GET /api/dishes/" + dish, 200,
                    "{\"id\":%d,\"restaurantId\":1,\"name\":\"Plat\",\"price\":9.5}".formatted(dish));
        }
    }

    @Test
    void ficheCreeeRemplaceeValideeSupprimee() throws Exception {
        save(1, 1, 500, "{\"code\":\"gluten\",\"presenceLevel\":\"CONTAINS\"}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"))
                .andExpect(jsonPath("$.allergens[0].code").value("GLUTEN"))
                .andExpect(jsonPath("$.disclaimer").isNotEmpty());
        assertThat(RESTAURANT.calls()).containsExactly("GET /api/dishes/1");

        mvc.perform(patch("/nutrition/dishes/1/verification").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"VERIFIED\"}")).andExpect(status().isOk());

        // Même allergène réinséré, et la fiche modifiée redevient UNVERIFIED
        save(1, 1, 450, "{\"code\":\"GLUTEN\",\"presenceLevel\":\"MAY_CONTAIN\"}").andExpect(status().isOk());
        mvc.perform(get("/nutrition/dishes/1")).andExpect(jsonPath("$.caloriesKcal").value(450))
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"))
                .andExpect(jsonPath("$.allergens.length()").value(1));

        mvc.perform(delete("/nutrition/dishes/1")).andExpect(status().isNoContent());
        mvc.perform(get("/nutrition/dishes/1")).andExpect(status().isNotFound());
    }

    @Test
    void filtreCaloriesEtAllergenes() throws Exception {
        save(2, 1, 300, "{\"code\":\"MILK\",\"presenceLevel\":\"MAY_CONTAIN\"}");
        save(3, 1, 400, "");
        save(4, 1, 900, "");
        mvc.perform(get("/nutrition/dishes?maxCalories=600&excludeAllergens=MILK,NUTS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.dishId==3)]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.dishId==2)]").isEmpty())
                .andExpect(jsonPath("$[?(@.dishId==4)]").isEmpty());
        mvc.perform(get("/nutrition/dishes?excludeAllergens=BANANE")).andExpect(status().isBadRequest());
        mvc.perform(get("/nutrition/dishes?maxCalories=-1")).andExpect(status().isBadRequest());
    }

    @Test
    void reglesEtErreursDistantes() throws Exception {
        save(5, 2, 300, "").andExpect(status().isForbidden());
        save(5, 1, -1, "").andExpect(status().isBadRequest());
        save(77, 1, 300, "").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DISH_NOT_FOUND"));
        RESTAURANT.on("GET /api/dishes/5", 500, "{}");
        save(5, 1, 300, "").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("RESTAURANT_UNAVAILABLE"));
        mvc.perform(get("/nutrition/dishes/5")).andExpect(status().isNotFound());
    }

    @Test
    void referentielDes14Allergenes() throws Exception {
        mvc.perform(get("/nutrition/allergens")).andExpect(jsonPath("$.length()").value(14));
    }

    @Test
    void dishDeletedIdempotentEtFiltreVerifiedOnly() throws Exception {
        save(8, 1, 420, "").andExpect(status().isCreated());
        mvc.perform(get("/nutrition/dishes?verifiedOnly=true&restaurantId=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.dishId==8)]").isEmpty());

        mvc.perform(patch("/nutrition/dishes/8/verification").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"VERIFIED\"}")).andExpect(status().isOk());
        mvc.perform(get("/nutrition/dishes?verifiedOnly=true&restaurantId=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.dishId==8)]").isNotEmpty());

        var event = java.util.Map.<String, Object>of(
                "eventId", "evt-dish-del-8",
                "eventType", "DishDeleted",
                "payload", java.util.Map.of("dishId", 8L, "restaurantId", 1L));
        eventListener.onDishDeleted(event);
        eventListener.onDishDeleted(event);
        mvc.perform(get("/nutrition/dishes/8")).andExpect(status().isNotFound());
    }

    private ResultActions save(long dish, long restaurant, int calories, String allergens) throws Exception {
        return mvc.perform(put("/nutrition/dishes/" + dish).contentType(MediaType.APPLICATION_JSON).content("""
                {"restaurantId":%d,"servingSize":"350 g","caloriesKcal":%d,"proteinGrams":12.5,"allergens":[%s]}"""
                .formatted(restaurant, calories, allergens)));
    }
}
