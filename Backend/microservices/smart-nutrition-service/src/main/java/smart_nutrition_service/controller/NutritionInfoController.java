package smart_nutrition_service.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import smart_nutrition_service.dto.AllergenResponse;
import smart_nutrition_service.dto.NutritionRequest;
import smart_nutrition_service.dto.NutritionResponse;
import smart_nutrition_service.dto.VerificationRequest;
import smart_nutrition_service.service.NutritionService;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/nutrition")
@RequiredArgsConstructor
@Tag(name = "Smart Nutrition", description = "Gestion des valeurs nutritionnelles, allergènes et filtrage des plats (YummyGo)")
public class NutritionInfoController {

    private final NutritionService service;

    @GetMapping("/dishes/{dishId}")
    public NutritionResponse get(@PathVariable Long dishId) {
        return service.get(dishId);
    }

    /** Exemple : /nutrition/dishes?maxCalories=600&excludeAllergens=GLUTEN,MILK&restaurantId=1&verifiedOnly=true */
    @GetMapping("/dishes")
    public List<NutritionResponse> search(@RequestParam(required = false) @PositiveOrZero Integer maxCalories,
                                          @RequestParam(required = false) Set<String> excludeAllergens,
                                          @RequestParam(required = false) Long restaurantId,
                                          @RequestParam(required = false) Boolean verifiedOnly) {
        return service.search(maxCalories, excludeAllergens, restaurantId, verifiedOnly);
    }

    /** Crée (201) ou remplace (200) la fiche, après vérification du plat auprès de restaurant-service. */
    @PutMapping("/dishes/{dishId}")
    public ResponseEntity<NutritionResponse> save(@PathVariable Long dishId,
                                                  @Valid @RequestBody NutritionRequest request) {
        NutritionService.Saved saved = service.save(dishId, request);
        return ResponseEntity.status(saved.created() ? HttpStatus.CREATED : HttpStatus.OK).body(saved.info());
    }

    @PatchMapping("/dishes/{dishId}/verification")
    public NutritionResponse verify(@PathVariable Long dishId, @Valid @RequestBody VerificationRequest request) {
        return service.verify(dishId, request.status());
    }

    @DeleteMapping("/dishes/{dishId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long dishId) {
        service.delete(dishId);
    }

    @GetMapping("/allergens")
    public List<AllergenResponse> allergens() {
        return service.allergens();
    }
}
