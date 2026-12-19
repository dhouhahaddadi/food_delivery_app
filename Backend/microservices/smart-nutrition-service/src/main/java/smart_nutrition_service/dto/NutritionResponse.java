package smart_nutrition_service.dto;

import smart_nutrition_service.entity.DishAllergen;
import smart_nutrition_service.entity.NutritionInfo;
import smart_nutrition_service.entity.VerificationStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record NutritionResponse(
        Long dishId, Long restaurantId, String servingSize, Integer caloriesKcal,
        BigDecimal proteinGrams, BigDecimal carbohydrateGrams, BigDecimal fatGrams, BigDecimal fiberGrams,
        Integer sodiumMg, String source, VerificationStatus verificationStatus, Instant updatedAt,
        List<DishAllergenDto> allergens, String disclaimer) {

    private static final String DISCLAIMER =
            "Informations indicatives fournies par le restaurant, hors avis médical.";

    public static NutritionResponse from(NutritionInfo n, List<DishAllergen> allergens) {
        return new NutritionResponse(n.getDishId(), n.getRestaurantId(), n.getServingSize(), n.getCaloriesKcal(),
                n.getProteinGrams(), n.getCarbohydrateGrams(), n.getFatGrams(), n.getFiberGrams(),
                n.getSodiumMg(), n.getSource(), n.getVerificationStatus(), n.getUpdatedAt(),
                allergens.stream().map(a -> new DishAllergenDto(
                        a.getAllergen().getCode(), a.getPresenceLevel(), a.getNote())).toList(),
                DISCLAIMER);
    }
}
