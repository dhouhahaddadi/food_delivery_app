package smart_nutrition_service.dto;

import jakarta.validation.constraints.NotNull;
import smart_nutrition_service.entity.VerificationStatus;

public record VerificationRequest(@NotNull VerificationStatus status) {
}
