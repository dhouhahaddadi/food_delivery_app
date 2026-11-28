package tn.esprit.orderpayment.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.orderpayment.dto.OrderItemRequest;
import tn.esprit.orderpayment.dto.OrderRequest;
import tn.esprit.orderpayment.dto.OrderResponse;
import tn.esprit.orderpayment.entity.Order;
import tn.esprit.orderpayment.entity.OrderItem;
import tn.esprit.orderpayment.entity.OrderStatus;
import tn.esprit.orderpayment.exception.ConflictException;
import tn.esprit.orderpayment.exception.ResourceNotFoundException;
import tn.esprit.orderpayment.mapper.OrderMapper;
import tn.esprit.orderpayment.repository.OrderRepository;

import java.util.List;

@Service
@Transactional
public class OrderService {

	private final OrderRepository orderRepository;

	public OrderService(OrderRepository orderRepository) {
		this.orderRepository = orderRepository;
	}

	// POST /orders : crée un panier (commande au statut CART)
	public OrderResponse create(OrderRequest request) {
		Order saved = orderRepository.save(OrderMapper.toEntity(request));
		return OrderMapper.toResponse(saved);
	}

	// GET /orders/{id}
	@Transactional(readOnly = true)
	public OrderResponse findById(Long id) {
		Order order = getOrderEntity(id);
		return OrderMapper.toResponse(order);
	}

	// GET /orders?userId={id}
	@Transactional(readOnly = true)
	public List<OrderResponse> findByUserId(Long userId) {
		return orderRepository.findByUserId(userId).stream().map(OrderMapper::toResponse).toList();
	}

	// POST /orders/{id}/items : ajoute un plat au panier et recalcule le total
	public OrderResponse addItem(Long orderId, OrderItemRequest request) {
		Order order = getOrderEntity(orderId);
		if (order.getStatus() != OrderStatus.CART) {
			throw new ConflictException("Items can only be added when order status is CART");
		}

		OrderItem item = new OrderItem();
		item.setDishId(request.dishId());
		item.setQuantity(request.quantity());
		item.setUnitPrice(10.0); // prix unitaire par défaut tant que restaurant-service n'est pas appelé

		order.addItem(item);
		recalculateTotal(order);

		Order saved = orderRepository.save(order);
		return OrderMapper.toResponse(saved);
	}

	// PUT /orders/{id}/confirm : passe la commande de CART à CONFIRMED
	public OrderResponse confirm(Long orderId) {
		Order order = getOrderEntity(orderId);
		if (order.getStatus() != OrderStatus.CART) {
			throw new ConflictException("Only an order in CART status can be confirmed");
		}
		if (order.getItems().isEmpty()) {
			throw new ConflictException("Cannot confirm an empty order");
		}

		order.setStatus(OrderStatus.CONFIRMED);
		Order saved = orderRepository.save(order);
		return OrderMapper.toResponse(saved);
	}

	// PUT /orders/{id}/cancel : annule la commande si elle n'est pas déjà payée ou annulée
	public OrderResponse cancel(Long orderId) {
		Order order = getOrderEntity(orderId);
		if (order.getStatus() == OrderStatus.PAID) {
			throw new ConflictException("A paid order cannot be cancelled");
		}
		if (order.getStatus() == OrderStatus.CANCELLED) {
			throw new ConflictException("Order is already cancelled");
		}

		order.setStatus(OrderStatus.CANCELLED);
		Order saved = orderRepository.save(order);
		return OrderMapper.toResponse(saved);
	}

	public Order getOrderEntity(Long id) {
		return orderRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Order", id));
	}

	private void recalculateTotal(Order order) {
		double total = order.getItems().stream()
				.mapToDouble(i -> i.getUnitPrice() * i.getQuantity())
				.sum();
		order.setTotalAmount(total);
	}
}