package tn.esprit.orderpayment.dto;

import jakarta.validation.constraints.NotNull;

/** Données pour créer un panier. */
public record OrderRequest(

		@NotNull(message = "userId is required")
		Long userId,

		@NotNull(message = "restaurantId is required")
		Long restaurantId
) {
}
