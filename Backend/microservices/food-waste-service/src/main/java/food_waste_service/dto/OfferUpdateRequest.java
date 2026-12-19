package food_waste_service.dto;

import food_waste_service.entity.OfferStatus;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;

/** Modification partielle : un champ absent reste inchangé. Seul le statut DISABLED est accepté. */
public record OfferUpdateRequest(
        @Positive @Digits(integer = 8, fraction = 2) BigDecimal discountedPrice,
        @Positive Integer quantityAvailable,
        @Future Instant expiresAt,
        OfferStatus status) {
}
