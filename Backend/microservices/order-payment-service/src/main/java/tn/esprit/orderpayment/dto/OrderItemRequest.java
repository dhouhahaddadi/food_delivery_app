package tn.esprit.orderpayment.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Données pour ajouter un plat au panier. offerId (facultatif) = offre anti-gaspillage à appliquer. */
public record OrderItemRequest(

        @NotNull(message = "dishId is required")
        Long dishId,

        @Min(value = 1, message = "quantity must be at least 1")
        int quantity,

        Long offerId
) {
}
