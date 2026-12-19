package tn.esprit.orderpayment.mapper;

import tn.esprit.orderpayment.dto.OrderItemResponse;
import tn.esprit.orderpayment.dto.OrderRequest;
import tn.esprit.orderpayment.dto.OrderResponse;
import tn.esprit.orderpayment.entity.Order;
import tn.esprit.orderpayment.entity.OrderItem;

/** Convertit les entités en DTO et inversement. */
public final class OrderMapper {

	private OrderMapper() {
	}

	public static Order toEntity(OrderRequest request) {
		return new Order(request.userId(), request.restaurantId());
	}

	public static OrderItemResponse toResponse(OrderItem item) {
		return new OrderItemResponse(item.getId(), item.getDishId(), item.getQuantity(), item.getUnitPrice(), item.getOfferId());
	}

	public static OrderResponse toResponse(Order order) {
		return new OrderResponse(
				order.getId(),
				order.getUserId(),
				order.getRestaurantId(),
				order.getTotalAmount(),
				order.getStatus(),
				order.getCreatedAt(),
				order.getItems().stream().map(OrderMapper::toResponse).toList());
	}
}
