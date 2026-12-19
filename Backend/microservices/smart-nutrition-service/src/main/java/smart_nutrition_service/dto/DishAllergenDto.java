package smart_nutrition_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import smart_nutrition_service.entity.PresenceLevel;

public record DishAllergenDto(
        @NotBlank String code,
        @NotNull PresenceLevel presenceLevel,
        @Size(max = 255) String note) {
}
