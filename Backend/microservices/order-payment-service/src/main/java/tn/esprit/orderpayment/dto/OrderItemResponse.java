package tn.esprit.orderpayment.dto;

/** Ligne de commande renvoyée par l'API. */
public record OrderItemResponse(
		Long id,
		Long dishId,
		int quantity,
		double unitPrice
) {
}
