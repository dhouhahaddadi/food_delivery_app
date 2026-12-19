package food_waste_service.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;

/** startsAt absent = l'offre démarre immédiatement. Le prix normal vient de restaurant-service. */
public record OfferRequest(
        @NotNull Long restaurantId,
        @NotNull Long dishId,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal discountedPrice,
        @NotNull @Positive Integer quantityAvailable,
        Instant startsAt,
        @NotNull @Future Instant expiresAt) {
}
