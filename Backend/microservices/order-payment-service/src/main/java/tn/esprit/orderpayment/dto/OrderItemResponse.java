package tn.esprit.orderpayment.dto;

/** Ligne de commande renvoyée par l'API. offerId est null au prix normal. */
public record OrderItemResponse(
		Long id,
		Long dishId,
		int quantity,
		double unitPrice,
		Long offerId
) {
}
