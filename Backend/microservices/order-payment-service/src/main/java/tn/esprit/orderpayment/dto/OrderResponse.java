package tn.esprit.orderpayment.dto;

import tn.esprit.orderpayment.entity.OrderStatus;

import java.time.LocalDateTime;
import java.util.List;

/** Commande renvoyée par l'API. */
public record OrderResponse(
		Long id,
		Long userId,
		Long restaurantId,
		double totalAmount,
		OrderStatus status,
		LocalDateTime createdAt,
		List<OrderItemResponse> items
) {
}
