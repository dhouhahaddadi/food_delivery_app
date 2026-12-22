package tn.esprit.orderpayment.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.orderpayment.client.dto.AvailabilityDto;
import tn.esprit.orderpayment.dto.OrderDetailsResponse;
import tn.esprit.orderpayment.dto.OrderItemRequest;
import tn.esprit.orderpayment.dto.OrderRequest;
import tn.esprit.orderpayment.dto.OrderResponse;
import tn.esprit.orderpayment.entity.Order;
import tn.esprit.orderpayment.entity.OrderItem;
import tn.esprit.orderpayment.entity.OrderStatus;
import tn.esprit.orderpayment.exception.ConflictException;
import tn.esprit.orderpayment.exception.ResourceNotFoundException;
import tn.esprit.orderpayment.mapper.OrderMapper;
import tn.esprit.orderpayment.messaging.OrderEventPublisher;
import tn.esprit.orderpayment.repository.OrderRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@Transactional
public class OrderService {

	private final OrderRepository orderRepository;
	private final RemoteCatalog remote; // appels synchrones vers les autres services
	private final OrderEventPublisher eventPublisher;

	public OrderService(OrderRepository orderRepository, RemoteCatalog remote, OrderEventPublisher eventPublisher) {
		this.orderRepository = orderRepository;
		this.remote = remote;
		this.eventPublisher = eventPublisher;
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

	// GET /orders/{id}/details : commande + client + restaurant (2 appels Feign)
	@Transactional(readOnly = true)
	public OrderDetailsResponse findDetails(Long id) {
		Order order = getOrderEntity(id);
		return new OrderDetailsResponse(OrderMapper.toResponse(order),
				remote.getUser(order.getUserId()), remote.getRestaurant(order.getRestaurantId()));
	}

	// GET /orders?userId={id}
	@Transactional(readOnly = true)
	public List<OrderResponse> findByUserId(Long userId) {
		return orderRepository.findByUserId(userId).stream().map(OrderMapper::toResponse).toList();
	}

	// POST /orders/{id}/items : ajoute un plat au panier, au prix donné par restaurant-service
	// (ou au prix réduit de l'offre donnée par food-waste-service), et recalcule le total
	public OrderResponse addItem(Long orderId, OrderItemRequest request) {
		Order order = getOrderEntity(orderId);
		if (order.getStatus() != OrderStatus.CART) {
			throw new ConflictException("Items can only be added when order status is CART");
		}

		AvailabilityDto.Dish dish = remote.checkDishes(order.getRestaurantId(), List.of(request.dishId()))
				.get(request.dishId());
		BigDecimal unitPrice = request.offerId() == null ? dish.price()
				: remote.getUsableOffer(request.offerId(), order.getRestaurantId(), request.dishId(), request.quantity())
						.discountedPrice();

		OrderItem item = new OrderItem();
		item.setDishId(request.dishId());
		item.setQuantity(request.quantity());
		item.setOfferId(request.offerId());
		item.setUnitPrice(unitPrice.doubleValue()); // prix figé : il ne change plus ensuite

		order.addItem(item);
		recalculateTotal(order);

		Order saved = orderRepository.save(order);
		return OrderMapper.toResponse(saved);
	}

	// DELETE /orders/{id}/items/{itemId} : retire un plat du panier et recalcule le total
	public void removeItem(Long orderId, Long itemId) {
		Order order = getOrderEntity(orderId);
		if (order.getStatus() != OrderStatus.CART) {
			throw new ConflictException("Items can only be removed when order status is CART");
		}
		if (!order.getItems().removeIf(item -> item.getId().equals(itemId))) {
			throw new ResourceNotFoundException("Order item", itemId);
		}
		recalculateTotal(order);
	}

	// PUT /orders/{id}/confirm : passe la commande de CART à CONFIRMED après vérification
	// de l'utilisateur et des plats, puis réservation des offres anti-gaspillage
	public OrderResponse confirm(Long orderId) {
		Order order = getOrderEntity(orderId);
		if (order.getStatus() != OrderStatus.CART) {
			throw new ConflictException("Only an order in CART status can be confirmed");
		}
		if (order.getItems().isEmpty()) {
			throw new ConflictException("Cannot confirm an empty order");
		}

		if (!remote.getUser(order.getUserId()).active()) {
			throw new ConflictException("User " + order.getUserId() + " is disabled");
		}
		remote.checkDishes(order.getRestaurantId(),
				order.getItems().stream().map(OrderItem::getDishId).distinct().toList());
		Map<Long, Integer> offers = reservedOffers(order);
		if (!offers.isEmpty()) {
			remote.reserveOffers(orderId, offers);
		}

		order.setStatus(OrderStatus.CONFIRMED);
		Order saved = orderRepository.save(order);
		eventPublisher.publishOrderCreated(saved);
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

		if (order.getStatus() == OrderStatus.CONFIRMED && !reservedOffers(order).isEmpty()) {
			remote.releaseOffers(orderId);
		}
		order.setStatus(OrderStatus.CANCELLED);
		Order saved = orderRepository.save(order);
		return OrderMapper.toResponse(saved);
	}

	public Order getOrderEntity(Long id) {
		return orderRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Order", id));
	}

	/** Quantité totale à réserver par offre (une offre peut figurer sur plusieurs lignes). */
	private Map<Long, Integer> reservedOffers(Order order) {
		return order.getItems().stream().filter(i -> i.getOfferId() != null)
				.collect(Collectors.toMap(OrderItem::getOfferId, OrderItem::getQuantity, Integer::sum, TreeMap::new));
	}

	private void recalculateTotal(Order order) {
		double total = order.getItems().stream()
				.mapToDouble(i -> i.getUnitPrice() * i.getQuantity())
				.sum();
		order.setTotalAmount(total);
	}
}