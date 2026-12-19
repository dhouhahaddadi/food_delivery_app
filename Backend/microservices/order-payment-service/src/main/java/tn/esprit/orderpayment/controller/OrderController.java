package tn.esprit.orderpayment.controller;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.orderpayment.dto.OrderDetailsResponse;
import tn.esprit.orderpayment.dto.OrderItemRequest;
import tn.esprit.orderpayment.dto.OrderRequest;
import tn.esprit.orderpayment.dto.OrderResponse;
import tn.esprit.orderpayment.service.OrderService;

import java.net.URI;
import java.util.List;

// Préfixe /orders : la gateway transmet le chemin tel quel
@RestController
@RequestMapping("/orders")
public class OrderController {

	private final OrderService orderService;

	// Port de l'instance, pour voir laquelle répond quand on lance plusieurs instances
	@Value("${server.port}")
	private String port;

	public OrderController(OrderService orderService) {
		this.orderService = orderService;
	}

	// GET /orders/hello : endpoint de test (gateway + Eureka)
	@GetMapping("/hello")
	public String hello() {
		return "Order & Payment Service OK - instance port " + port;
	}

	// POST /orders : créer un panier (201)
	@PostMapping
	public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderRequest request) {
		OrderResponse created = orderService.create(request);
		URI location = ServletUriComponentsBuilder.fromCurrentRequest()
				.path("/{id}").buildAndExpand(created.id()).toUri();
		return ResponseEntity.created(location).body(created);
	}

	// GET /orders/{id} : consulter une commande (200 / 404)
	@GetMapping("/{id}")
	public OrderResponse findById(@PathVariable Long id) {
		return orderService.findById(id);
	}

	// GET /orders?userId={id} : commandes d'un utilisateur (200)
	@GetMapping
	public List<OrderResponse> findByUserId(@RequestParam Long userId) {
		return orderService.findByUserId(userId);
	}

	// GET /orders/{id}/details : commande enrichie avec le client et le restaurant (200 / 404 / 503)
	@GetMapping("/{id}/details")
	public OrderDetailsResponse findDetails(@PathVariable Long id) {
		return orderService.findDetails(id);
	}

	// POST /orders/{id}/items : ajouter un plat au panier (201 / 404 / 409 / 503)
	@PostMapping("/{id}/items")
	@ResponseStatus(HttpStatus.CREATED)
	public OrderResponse addItem(@PathVariable Long id, @Valid @RequestBody OrderItemRequest request) {
		return orderService.addItem(id, request);
	}

	// DELETE /orders/{id}/items/{itemId} : retirer un plat du panier (204 / 404 / 409)
	@DeleteMapping("/{id}/items/{itemId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void removeItem(@PathVariable Long id, @PathVariable Long itemId) {
		orderService.removeItem(id, itemId);
	}

	// PUT /orders/{id}/confirm : confirmer la commande (200 / 404 / 409 / 503)
	@PutMapping("/{id}/confirm")
	public OrderResponse confirm(@PathVariable Long id) {
		return orderService.confirm(id);
	}

	// PUT /orders/{id}/cancel : annuler la commande (200 / 404 / 409, 503 si une offre ne peut pas être libérée)
	@PutMapping("/{id}/cancel")
	public OrderResponse cancel(@PathVariable Long id) {
		return orderService.cancel(id);
	}
}