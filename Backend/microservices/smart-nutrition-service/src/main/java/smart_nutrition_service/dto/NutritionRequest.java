package smart_nutrition_service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** allergens absent = aucun allergène déclaré. */
public record NutritionRequest(
        @NotNull Long restaurantId,
        @Size(max = 50) String servingSize,
        @NotNull @PositiveOrZero Integer caloriesKcal,
        @PositiveOrZero @Digits(integer = 6, fraction = 2) BigDecimal proteinGrams,
        @PositiveOrZero @Digits(integer = 6, fraction = 2) BigDecimal carbohydrateGrams,
        @PositiveOrZero @Digits(integer = 6, fraction = 2) BigDecimal fatGrams,
        @PositiveOrZero @Digits(integer = 6, fraction = 2) BigDecimal fiberGrams,
        @PositiveOrZero Integer sodiumMg,
        @Size(max = 255) String source,
        List<@Valid @NotNull DishAllergenDto> allergens) {
}
