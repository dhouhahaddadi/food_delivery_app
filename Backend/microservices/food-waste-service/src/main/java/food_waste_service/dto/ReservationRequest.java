package food_waste_service.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ReservationRequest(@NotNull Long orderId, @NotNull @Positive Integer quantity) {
}
